package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.config.ConditionRegistry;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.HealRule;
import net.dvmn2.medicineplugin.config.TreatmentDef;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Runs the timed use of treatment items and of empty-handed resuscitation. A use is a session that survives only
 * while the user stays close, keeps the item and the target still needs it. Main thread only.
 */
public final class TreatmentManager {

    /** Result of trying to start a use. */
    public enum UseResult { STARTED, DONE, NO_PERMISSION, NO_SELF, NO_OTHERS, NOTHING_TO_TREAT, BUSY }

    private static final long CHECK_PERIOD_TICKS = 4L;
    private static final double CHECK_PERIOD_SECONDS = 0.2;
    private static final double MAX_DISTANCE_BLOCKS = 3.5;
    private static final int PERCENT = 100;

    private final Plugin plugin;
    private final Supplier<Definitions> definitions;
    private final Supplier<MedicineSettings> settings;
    private final MedicineManager manager;
    private final TreatmentItemFactory items;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private BukkitTask task;

    public TreatmentManager(Plugin plugin, Supplier<Definitions> definitions, Supplier<MedicineSettings> settings,
                            MedicineManager manager, TreatmentItemFactory items) {
        this.plugin = plugin;
        this.definitions = definitions;
        this.settings = settings;
        this.manager = manager;
        this.items = items;
    }

    /** Starts the check task. */
    public void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::check, CHECK_PERIOD_TICKS, CHECK_PERIOD_TICKS);
    }

    /** Stops the task and drops every session. */
    public void shutdown() {
        if (task != null) {
            task.cancel();
        }
        sessions.clear();
    }

    /** Drops the session of a player who left. */
    public void cancel(UUID userId) {
        sessions.remove(userId);
    }

    /**
     * Tries to use a treatment item, or to resuscitate when {@code def} is {@code null}.
     *
     * @param user   the player using it
     * @param target the player being treated, possibly the same
     * @param def    the item definition, or {@code null} for empty-handed resuscitation
     */
    public UseResult start(Player user, Player target, @Nullable TreatmentDef def) {
        boolean self = user.getUniqueId().equals(target.getUniqueId());
        if (!user.hasPermission(Permissions.TREAT)) {
            return UseResult.NO_PERMISSION;
        }
        if (def != null && (self && !def.self() || !self && !def.others())) {
            return self ? UseResult.NO_SELF : UseResult.NO_OTHERS;
        }
        if (sessions.containsKey(user.getUniqueId())) {
            return UseResult.BUSY;
        }
        if (!isNeeded(def, target)) {
            return UseResult.NOTHING_TO_TREAT;
        }
        double seconds = def != null ? def.useSeconds() : settings.get().unconscious().cprSeconds();
        Session session = new Session(user.getUniqueId(), target.getUniqueId(), def == null ? null : def.id(), seconds);
        if (seconds <= 0) {
            complete(user, target, def);
            return UseResult.DONE;
        }
        sessions.put(user.getUniqueId(), session);
        return UseResult.STARTED;
    }

    private void check() {
        Iterator<Session> iterator = sessions.values().iterator();
        while (iterator.hasNext()) {
            Session session = iterator.next();
            Player user = Bukkit.getPlayer(session.userId);
            Player target = Bukkit.getPlayer(session.targetId);
            TreatmentDef def = session.treatmentId == null
                    ? null : definitions.get().treatments().get(session.treatmentId);
            if (!isValid(user, target, def, session)) {
                iterator.remove();
                if (user != null) {
                    user.sendActionBar(Lang.get(Lang.Key.TREAT_INTERRUPTED, user));
                }
                continue;
            }
            session.elapsedSeconds += CHECK_PERIOD_SECONDS;
            if (session.elapsedSeconds >= session.totalSeconds) {
                iterator.remove();
                complete(user, target, def);
            } else {
                int percent = (int) (session.elapsedSeconds / session.totalSeconds * PERCENT);
                user.sendActionBar(Lang.get(Lang.Key.TREAT_PROGRESS, user,
                        Placeholder.unparsed("percent", String.valueOf(percent))));
            }
        }
    }

    private boolean isValid(@Nullable Player user, @Nullable Player target, @Nullable TreatmentDef def,
                            Session session) {
        if (user == null || target == null || manager.isUnconscious(user.getUniqueId())) {
            return false;
        }
        if (session.treatmentId != null && !holds(user, def)) {
            return false;
        }
        boolean sameWorld = user.getWorld().equals(target.getWorld());
        if (!sameWorld || user.getLocation().distance(target.getLocation()) > MAX_DISTANCE_BLOCKS) {
            return false;
        }
        return isNeeded(def, target);
    }

    private boolean holds(Player user, @Nullable TreatmentDef def) {
        TreatmentDef held = items.identify(user.getInventory().getItemInMainHand());
        return def != null && held != null && held.id().equals(def.id());
    }

    private boolean isNeeded(@Nullable TreatmentDef def, Player target) {
        PlayerHealth health = manager.health(target.getUniqueId());
        if (def == null) {
            return health.isUnconscious() && settings.get().unconscious().cprSeconds() > 0;
        }
        return def.revives() && health.isUnconscious() || !pick(health, def).isEmpty();
    }

    private void complete(Player user, Player target, @Nullable TreatmentDef def) {
        boolean self = user.getUniqueId().equals(target.getUniqueId());
        PlayerHealth health = manager.health(target.getUniqueId());
        if (health.isUnconscious() && (def == null || def.revives())) {
            manager.revive(target, self ? null : user);
            user.sendMessage(Lang.get(Lang.Key.REVIVE_DONE, user, Placeholder.unparsed("player", target.getName())));
        } else if (def != null) {
            for (Pick pick : pick(health, def)) {
                manager.cure(target.getUniqueId(), pick.condition, pick.remove);
            }
            user.sendMessage(Lang.get(Lang.Key.TREAT_DONE, user, Placeholder.unparsed("player", target.getName())));
            if (!self) {
                target.sendMessage(Lang.get(Lang.Key.TREATED_BY, target,
                        Placeholder.unparsed("player", user.getName())));
            }
        }
        if (def != null && def.consume() && user.getGameMode() != GameMode.CREATIVE) {
            ItemStack hand = user.getInventory().getItemInMainHand();
            hand.setAmount(hand.getAmount() - 1);
        }
    }

    private List<Pick> pick(PlayerHealth health, TreatmentDef def) {
        ConditionRegistry registry = definitions.get().conditions();
        List<Condition> sorted = new ArrayList<>(health.conditions());
        sorted.sort(Comparator.comparingInt(Condition::severity).reversed());
        List<Pick> result = new ArrayList<>();
        for (Condition condition : sorted) {
            if (result.size() >= def.maxPerUse()) {
                break;
            }
            for (HealRule rule : def.heals()) {
                boolean matches = rule.conditionId().equals(condition.id())
                        && condition.severity() <= rule.maxSeverity() && registry.get(condition.id()) != null;
                if (matches) {
                    result.add(new Pick(condition, rule.remove()));
                    break;
                }
            }
        }
        return result;
    }

    private record Pick(Condition condition, boolean remove) {
    }

    private static final class Session {

        private final UUID userId;
        private final UUID targetId;
        private final @Nullable String treatmentId;
        private final double totalSeconds;
        private double elapsedSeconds;

        Session(UUID userId, UUID targetId, @Nullable String treatmentId, double totalSeconds) {
            this.userId = userId;
            this.targetId = targetId;
            this.treatmentId = treatmentId;
            this.totalSeconds = totalSeconds;
        }
    }
}
