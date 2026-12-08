package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.ConditionResult;
import net.dvmn2.medicineplugin.api.ConditionView;
import net.dvmn2.medicineplugin.api.DownResult;
import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.api.PlayerConditionApplyEvent;
import net.dvmn2.medicineplugin.api.PlayerConditionRemoveEvent;
import net.dvmn2.medicineplugin.api.PlayerDownedEvent;
import net.dvmn2.medicineplugin.api.PlayerRevivedEvent;
import net.dvmn2.medicineplugin.config.ConditionDef;
import net.dvmn2.medicineplugin.config.ConditionRegistry;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.SpawnRule;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import net.dvmn2.medicineplugin.storage.HealthStore;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Owns the medical state of every known player: ticks it once per second for online players, catches up the
 * time spent offline when a player joins, and offers the operations behind the API, the commands and the
 * listeners. Main thread only; the file write is the only asynchronous step.
 */
public final class MedicineManager {

    private static final long TICKS_PER_SECOND = 20L;
    private static final double TICK_SECONDS = 1.0;
    private static final double OFFLINE_STEP_SECONDS = 5.0;
    private static final double MILLIS_PER_SECOND = 1000.0;
    private static final double SECONDS_PER_HOUR = 3600.0;
    private static final int MAX_CONDITIONS_PER_PLAYER = 64;
    private static final double VANILLA_FOOD_STEP = 5.0;
    private static final int VANILLA_FOOD_MAX = 20;
    private static final double MIN_ALIVE_HEALTH = 0.5;

    private final Plugin plugin;
    private final Supplier<MedicineSettings> settings;
    private final Supplier<Definitions> definitions;
    private final HealthSimulator simulator;
    private final EffectSync effects;
    private final ClientSync client;
    private final HealthStore store;
    private final Map<UUID, PlayerHealth> states = new HashMap<>();
    private final Set<UUID> bledOut = new HashSet<>();
    private BukkitTask tickTask;
    private BukkitTask saveTask;

    public MedicineManager(Plugin plugin, Supplier<MedicineSettings> settings, Supplier<Definitions> definitions,
                           HealthSimulator simulator, EffectSync effects, ClientSync client, HealthStore store) {
        this.plugin = plugin;
        this.settings = settings;
        this.definitions = definitions;
        this.simulator = simulator;
        this.effects = effects;
        this.client = client;
        this.store = store;
    }

    // ---------- Lifecycle ----------

    /** Loads the stored state, starts the tick and the periodic save, and takes over online players. */
    public void start() {
        states.putAll(store.load(settings.get().respawnMeterValue()));
        client.start();
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, TICKS_PER_SECOND, TICKS_PER_SECOND);
        scheduleSave();
        for (Player player : Bukkit.getOnlinePlayers()) {
            onJoin(player);
        }
    }

    /** Stops the tasks, releases online players and writes the state synchronously. Safe if start failed. */
    public void shutdown() {
        if (tickTask != null) {
            tickTask.cancel();
        }
        if (saveTask != null) {
            saveTask.cancel();
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            effects.release(player);
        }
        client.shutdown();
        store.writeSync(store.serialize(states));
    }

    /** Re-applies everything after {@code config.yml} was reloaded. */
    public void onSettingsReloaded() {
        scheduleSave();
        for (Player player : Bukkit.getOnlinePlayers()) {
            refresh(player, health(player.getUniqueId()), true);
        }
    }

    /** Catches up the offline period of a joining player and applies the state. */
    public void onJoin(Player player) {
        UUID id = player.getUniqueId();
        PlayerHealth health = states.get(id);
        if (health == null) {
            health = new PlayerHealth(settings.get().respawnMeterValue(), System.currentTimeMillis());
            states.put(id, health);
        } else {
            catchUp(player, health);
        }
        health.setLastSeenMillis(System.currentTimeMillis());
        refresh(player, health, true);
    }

    /** Stamps the quit time and releases everything applied to the player. */
    public void onQuit(Player player) {
        PlayerHealth health = states.get(player.getUniqueId());
        if (health != null) {
            health.setLastSeenMillis(System.currentTimeMillis());
        }
        effects.release(player);
        client.forget(player.getUniqueId());
        bledOut.remove(player.getUniqueId());
    }

    /** Resets the state of a player who died. */
    public void onDeath(Player player) {
        UUID id = player.getUniqueId();
        PlayerHealth health = health(id);
        health.setConscious();
        if (settings.get().clearOnDeath()) {
            for (Condition condition : new ArrayList<>(health.conditions())) {
                health.conditions().remove(condition);
                fireRemoved(id, condition, PlayerConditionRemoveEvent.Cause.DEATH);
            }
        }
        for (Need need : Need.values()) {
            health.setNeed(need, settings.get().respawnMeterValue());
        }
        effects.clearScreen(player, health);
        effects.release(player);
        client.forget(id);
    }

    /** Re-applies the state after a respawn. */
    public void onRespawn(Player player) {
        refresh(player, health(player.getUniqueId()), true);
    }

    /** Sends the state to a player whose client has just registered the mod channel. */
    public void onModRegistered(Player player) {
        client.send(player, health(player.getUniqueId()), true);
    }

    // ---------- Queries ----------

    /** Returns the live state of a player, creating a fresh one for an unknown UUID. */
    public PlayerHealth health(UUID playerId) {
        return states.computeIfAbsent(playerId,
                id -> new PlayerHealth(settings.get().respawnMeterValue(), System.currentTimeMillis()));
    }

    /** Returns a snapshot of the conditions of a player. */
    public List<ConditionView> conditionsOf(UUID playerId) {
        List<ConditionView> result = new ArrayList<>();
        for (Condition condition : health(playerId).conditions()) {
            result.add(new ConditionView(condition.id(), condition.part(), condition.severity(),
                    (int) condition.ageSeconds()));
        }
        return List.copyOf(result);
    }

    public boolean isUnconscious(UUID playerId) {
        PlayerHealth health = states.get(playerId);
        return health != null && health.isUnconscious();
    }

    public boolean hasMod(Player player) {
        return client.hasMod(player);
    }

    /** Returns true once if the player's death was caused by running out of bleed-out time. */
    public boolean consumeBledOut(UUID playerId) {
        return bledOut.remove(playerId);
    }

    // ---------- Conditions ----------

    /** Adds a condition or raises its severity. Works for offline players. */
    public ConditionResult apply(UUID playerId, String conditionId, BodyPart part, int severity,
                                 PlayerConditionApplyEvent.Cause cause) {
        ConditionDef def = definitions.get().conditions().get(conditionId);
        if (def == null) {
            return ConditionResult.UNKNOWN_CONDITION;
        }
        if (!def.parts().contains(part)) {
            return ConditionResult.INVALID_PART;
        }
        if (def.isMeterDriven()) {
            return ConditionResult.METER_DRIVEN;
        }
        Player online = Bukkit.getPlayer(playerId);
        if (online != null && online.hasPermission(Permissions.BYPASS)) {
            return ConditionResult.IMMUNE;
        }
        PlayerHealth health = health(playerId);
        int wanted = Math.max(1, Math.min(def.maxSeverity(), severity));
        if (isCovered(health, conditionId, part, wanted)) {
            return ConditionResult.UNCHANGED;
        }
        PlayerConditionApplyEvent event = new PlayerConditionApplyEvent(playerId, conditionId, part, wanted, cause);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return ConditionResult.CANCELLED;
        }
        int finalSeverity = Math.max(1, Math.min(def.maxSeverity(), event.getSeverity()));
        if (isCovered(health, conditionId, part, finalSeverity)) {
            return ConditionResult.UNCHANGED;
        }
        put(health, conditionId, part, finalSeverity);
        if (online != null) {
            refresh(online, health, false);
        }
        return ConditionResult.SUCCESS;
    }

    /** Removes a condition from one part or from every part. Returns how many were removed. */
    public int remove(UUID playerId, String conditionId, @Nullable BodyPart part,
                      PlayerConditionRemoveEvent.Cause cause) {
        PlayerHealth health = health(playerId);
        List<Condition> removed = new ArrayList<>();
        for (Condition condition : health.conditions()) {
            if (condition.id().equals(conditionId) && (part == null || condition.part() == part)) {
                removed.add(condition);
            }
        }
        health.conditions().removeAll(removed);
        for (Condition condition : removed) {
            fireRemoved(playerId, condition, cause);
        }
        refreshIfOnline(playerId, health);
        return removed.size();
    }

    /** Removes every condition of a player. Returns how many were removed. */
    public int removeAll(UUID playerId, PlayerConditionRemoveEvent.Cause cause) {
        int count = 0;
        for (String id : new HashSet<>(conditionIdsOf(playerId))) {
            count += remove(playerId, id, null, cause);
        }
        return count;
    }

    /** Treats one condition: removes it, or lowers its severity by one. */
    public void cure(UUID playerId, Condition target, boolean removeCompletely) {
        PlayerHealth health = health(playerId);
        Condition current = health.find(target.id(), target.part());
        if (current == null) {
            return;
        }
        if (removeCompletely || current.severity() <= 1) {
            health.conditions().remove(current);
            fireRemoved(playerId, current, PlayerConditionRemoveEvent.Cause.TREATMENT);
        } else {
            health.conditions().set(health.conditions().indexOf(current), current.withSeverity(current.severity() - 1));
        }
        refreshIfOnline(playerId, health);
    }

    // ---------- Needs ----------

    /** Changes a meter by a delta, clamping the result. */
    public void addNeed(UUID playerId, Need need, double delta) {
        PlayerHealth health = health(playerId);
        health.setNeed(need, health.getNeed(need) + delta);
    }

    /** Sets a meter. */
    public void setNeed(UUID playerId, Need need, double value) {
        health(playerId).setNeed(need, value);
        refreshIfOnline(playerId, health(playerId));
    }

    // ---------- Unconscious state ----------

    /** Makes an online player unconscious. */
    public DownResult down(Player player, PlayerDownedEvent.Cause cause) {
        PlayerHealth health = health(player.getUniqueId());
        if (health.isUnconscious()) {
            return DownResult.ALREADY_DOWN;
        }
        if (player.hasPermission(Permissions.BYPASS)) {
            return DownResult.IMMUNE;
        }
        PlayerDownedEvent event = new PlayerDownedEvent(player, cause);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return DownResult.CANCELLED;
        }
        MedicineSettings.Unconscious config = settings.get().unconscious();
        health.setUnconscious(config.bleedoutSeconds());
        player.setHealth(Math.min(config.healthHp(), maxHealth(player)));
        player.setFireTicks(0);
        player.setSprinting(false);
        player.sendMessage(Lang.get(Lang.Key.DOWNED_SELF, player));
        refresh(player, health, true);
        return DownResult.SUCCESS;
    }

    /** Brings an unconscious player back. Returns false if the player was conscious. */
    public boolean revive(Player player, @Nullable Player reviver) {
        PlayerHealth health = health(player.getUniqueId());
        if (!health.isUnconscious()) {
            return false;
        }
        health.setConscious();
        player.setHealth(Math.min(settings.get().unconscious().reviveHealthHp(), maxHealth(player)));
        Bukkit.getPluginManager().callEvent(new PlayerRevivedEvent(player, reviver));
        player.sendMessage(Lang.get(Lang.Key.REVIVED_SELF, player));
        refresh(player, health, true);
        return true;
    }

    /** Subtracts bleed-out time for damage taken while unconscious; the player dies when it runs out. */
    public void penalize(Player player, double damage) {
        PlayerHealth health = health(player.getUniqueId());
        if (!health.isUnconscious()) {
            return;
        }
        double left = health.getBleedoutSeconds() - damage * settings.get().unconscious().bleedoutSecondsPerHp();
        health.setBleedoutSeconds(Math.max(0, left));
        if (left <= 0) {
            bleedOut(player, health);
        }
    }

    /** Returns true if lethal damage should make this player unconscious instead of killing. */
    public boolean canFallUnconscious(Player player) {
        return settings.get().unconscious().enabled() && isTracked(player) && !hasTotemReady(player)
                && !health(player.getUniqueId()).isUnconscious();
    }

    /** Lowers health by damage over time; lethal damage makes the player unconscious or kills. */
    public void hurt(Player player, double amount, PlayerDownedEvent.Cause cause) {
        double left = player.getHealth() - amount;
        if (left > MIN_ALIVE_HEALTH) {
            player.setHealth(left);
            return;
        }
        if (canFallUnconscious(player) && down(player, cause) != DownResult.CANCELLED) {
            return;
        }
        player.setHealth(0.0);
    }

    // ---------- Internals ----------

    private void tick() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            PlayerHealth health = health(player.getUniqueId());
            health.setLastSeenMillis(System.currentTimeMillis());
            if (isTracked(player)) {
                HealthSimulator.Result result = simulator.step(health, TICK_SECONDS, player.isSprinting(),
                        new SimHooks(player.getUniqueId()));
                applyResult(player, health, result, PlayerDownedEvent.Cause.CONDITION);
            }
            refresh(player, health, false);
        }
    }

    private void catchUp(Player player, PlayerHealth health) {
        MedicineSettings current = settings.get();
        double elapsed = (System.currentTimeMillis() - health.getLastSeenMillis()) / MILLIS_PER_SECOND;
        double span = Math.min(elapsed, current.offlineMaxHours() * SECONDS_PER_HOUR)
                * current.offlineMultiplier();
        if (span <= 0 || !isTracked(player)) {
            return;
        }
        SimHooks hooks = new SimHooks(player.getUniqueId());
        double damage = 0;
        double heal = 0;
        for (double done = 0; done < span; done += OFFLINE_STEP_SECONDS) {
            HealthSimulator.Result step = simulator.step(health, Math.min(OFFLINE_STEP_SECONDS, span - done), false,
                    hooks);
            damage += step.damage();
            heal += step.heal();
            if (step.bledOut()) {
                health.setBleedoutSeconds(current.offlineGraceSeconds());
                break;
            }
        }
        applyResult(player, health, new HealthSimulator.Result(damage, heal, false), PlayerDownedEvent.Cause.OFFLINE);
    }

    private void applyResult(Player player, PlayerHealth health, HealthSimulator.Result result,
                             PlayerDownedEvent.Cause cause) {
        if (result.bledOut()) {
            bleedOut(player, health);
            return;
        }
        if (health.isUnconscious()) {
            return;
        }
        double net = result.damage() - result.heal();
        if (net > 0) {
            hurt(player, net, cause);
        } else if (net < 0) {
            player.setHealth(Math.min(maxHealth(player), player.getHealth() - net));
        }
    }

    private void bleedOut(Player player, PlayerHealth health) {
        bledOut.add(player.getUniqueId());
        health.setConscious();
        player.setHealth(0.0);
    }

    private void refresh(Player player, PlayerHealth health, boolean forceClient) {
        effects.sync(player, health);
        client.send(player, health, forceClient);
        if (settings.get().replaceVanillaHunger()) {
            int food = (int) Math.ceil(health.getNeed(Need.SATIETY) / VANILLA_FOOD_STEP);
            player.setFoodLevel(Math.max(0, Math.min(VANILLA_FOOD_MAX, food)));
        }
        if (health.isUnconscious()) {
            player.sendActionBar(Lang.get(Lang.Key.UNCONSCIOUS_BAR, player,
                    Placeholder.unparsed("seconds", String.valueOf((int) Math.ceil(health.getBleedoutSeconds())))));
        }
    }

    private void refreshIfOnline(UUID playerId, PlayerHealth health) {
        Player online = Bukkit.getPlayer(playerId);
        if (online != null) {
            refresh(online, health, false);
        }
    }

    /** Returns true if the player takes part in the simulation: survival or adventure and no bypass. */
    public boolean isTracked(Player player) {
        GameMode mode = player.getGameMode();
        return (mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE) && !player.hasPermission(Permissions.BYPASS);
    }

    private boolean isCovered(PlayerHealth health, String id, BodyPart part, int severity) {
        Condition existing = health.find(id, part);
        if (existing != null) {
            return existing.severity() >= severity;
        }
        return health.conditions().size() >= MAX_CONDITIONS_PER_PLAYER;
    }

    private void put(PlayerHealth health, String id, BodyPart part, int severity) {
        Condition existing = health.find(id, part);
        if (existing == null) {
            health.conditions().add(Condition.created(id, part, severity));
        } else {
            health.conditions().set(health.conditions().indexOf(existing), existing.withSeverity(severity));
        }
    }

    private List<String> conditionIdsOf(UUID playerId) {
        List<String> ids = new ArrayList<>();
        for (Condition condition : health(playerId).conditions()) {
            ids.add(condition.id());
        }
        return ids;
    }

    private void fireRemoved(UUID playerId, Condition condition, PlayerConditionRemoveEvent.Cause cause) {
        Bukkit.getPluginManager().callEvent(
                new PlayerConditionRemoveEvent(playerId, condition.id(), condition.part(), cause));
    }

    private void scheduleSave() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        long period = settings.get().saveIntervalSeconds() * TICKS_PER_SECOND;
        saveTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> store.writeAsync(store.serialize(states)),
                period, period);
    }

    private static double maxHealth(Player player) {
        AttributeInstance instance = player.getAttribute(Attribute.MAX_HEALTH);
        return instance == null ? 20.0 : instance.getValue();
    }

    private boolean hasTotemReady(Player player) {
        return settings.get().respectTotems()
                && (player.getInventory().getItemInMainHand().getType() == Material.TOTEM_OF_UNDYING
                || player.getInventory().getItemInOffHand().getType() == Material.TOTEM_OF_UNDYING);
    }

    /** Observer that turns simulator callbacks into events and spawned conditions. */
    private final class SimHooks implements HealthSimulator.Hooks {

        private final UUID playerId;

        SimHooks(UUID playerId) {
            this.playerId = playerId;
        }

        @Override
        public void onRemoved(Condition condition, PlayerConditionRemoveEvent.Cause cause) {
            fireRemoved(playerId, condition, cause);
        }

        @Override
        public void onSpawn(Condition source, SpawnRule rule) {
            ConditionRegistry registry = definitions.get().conditions();
            ConditionDef target = registry.get(rule.conditionId());
            if (target == null) {
                return;
            }
            BodyPart part = rule.samePart() ? source.part() : BodyPart.BODY;
            if (!target.parts().contains(part)) {
                part = target.parts().iterator().next();
            }
            apply(playerId, rule.conditionId(), part, rule.severity(), PlayerConditionApplyEvent.Cause.SPAWN);
        }
    }
}
