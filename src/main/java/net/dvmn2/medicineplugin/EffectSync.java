package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.bridge.Poses;
import net.dvmn2.medicineplugin.bridge.ScreenEffects;
import net.dvmn2.medicineplugin.bridge.SlotLocks;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.EffectRef;
import net.dvmn2.medicineplugin.model.Aggregate;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import net.dvmn2.medicineplugin.model.PoseKind;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Pushes the combined effect of a player's conditions into the game: screen effects, attribute modifiers, vanilla
 * potion effects, inventory slot locks and the body pose. Only differences are applied, so calling
 * {@link #sync} every second is cheap. Main thread only.
 */
public final class EffectSync {

    /** Length of the vanilla effect given each second; a little longer than the sync period, ticks. */
    private static final int POTION_DURATION_TICKS = 60;

    private final Supplier<Definitions> definitions;
    private final Supplier<MedicineSettings> settings;
    private final PluginKeys keys;
    private final ScreenEffects screen;
    private final SlotLocks locks;
    private final Poses poses;
    private final Map<UUID, Aggregate> applied = new HashMap<>();

    public EffectSync(Supplier<Definitions> definitions, Supplier<MedicineSettings> settings, PluginKeys keys,
                      ScreenEffects screen, SlotLocks locks, Poses poses) {
        this.definitions = definitions;
        this.settings = settings;
        this.keys = keys;
        this.screen = screen;
        this.locks = locks;
        this.poses = poses;
    }

    /** Applies the current state of the player. The first call after a join applies everything. */
    public void sync(Player player, PlayerHealth health) {
        Aggregate next = Aggregate.of(health, definitions.get().conditions(), settings.get());
        Aggregate previous = applied.put(player.getUniqueId(), next);
        syncScreen(player, health, next, previous);
        if (previous == null || previous.speed() != next.speed()) {
            setModifier(player, Attribute.MOVEMENT_SPEED, keys.speedModifier(), next.speed());
        }
        if (previous == null || previous.jump() != next.jump()) {
            setModifier(player, Attribute.JUMP_STRENGTH, keys.jumpModifier(), next.jump());
        }
        if (previous == null || previous.attack() != next.attack()) {
            setModifier(player, Attribute.ATTACK_DAMAGE, keys.attackModifier(), next.attack());
        }
        if (previous == null || previous.mining() != next.mining()) {
            setModifier(player, Attribute.BLOCK_BREAK_SPEED, keys.miningModifier(), next.mining());
        }
        if (previous == null || !previous.lockedSlots().equals(next.lockedSlots())
                || !previous.lockedCrafting().equals(next.lockedCrafting())) {
            locks.set(player, next.lockedSlots(), next.lockedCrafting());
        }
        poses.hold(player, next.pose());
        applyPotions(player, next);
    }

    /** Returns the aggregate applied last, or {@code null} if the player was never synced. */
    public Aggregate current(UUID playerId) {
        return applied.get(playerId);
    }

    /** Returns true if the player must stay in a pose; used to veto GSit's own stop events. */
    public PoseKind requiredPose(UUID playerId) {
        Aggregate aggregate = applied.get(playerId);
        return aggregate == null ? PoseKind.NONE : aggregate.pose();
    }

    /**
     * Removes everything this class applied except the screen effects, which are cleaned by the next
     * {@link #sync} through the persisted effect list.
     */
    public void release(Player player) {
        applied.remove(player.getUniqueId());
        setModifier(player, Attribute.MOVEMENT_SPEED, keys.speedModifier(), 0);
        setModifier(player, Attribute.JUMP_STRENGTH, keys.jumpModifier(), 0);
        setModifier(player, Attribute.ATTACK_DAMAGE, keys.attackModifier(), 0);
        setModifier(player, Attribute.BLOCK_BREAK_SPEED, keys.miningModifier(), 0);
        locks.clear(player);
        poses.hold(player, PoseKind.NONE);
    }

    /** Removes the screen effects the plugin granted; used after death and by {@code /medicine clear}. */
    public void clearScreen(Player player, PlayerHealth health) {
        for (String name : health.appliedEffects()) {
            screen.remove(player, name);
        }
        health.appliedEffects().clear();
        Aggregate known = applied.get(player.getUniqueId());
        if (known != null) {
            applied.put(player.getUniqueId(), new Aggregate(Map.of(), known.speed(), known.jump(), known.attack(),
                    known.mining(), known.lockedSlots(), known.lockedCrafting(), known.pose(), known.potions()));
        }
    }

    private void syncScreen(Player player, PlayerHealth health, Aggregate next, Aggregate previous) {
        Set<String> stale = new HashSet<>(health.appliedEffects());
        stale.removeAll(next.effects().keySet());
        for (String name : stale) {
            screen.remove(player, name);
        }
        for (EffectRef effect : next.effects().values()) {
            if (previous == null || !effect.equals(previous.effects().get(effect.name()))) {
                screen.apply(player, effect);
            }
        }
        health.appliedEffects().clear();
        health.appliedEffects().addAll(next.effects().keySet());
    }

    private void applyPotions(Player player, Aggregate aggregate) {
        for (Map.Entry<PotionEffectType, Integer> entry : aggregate.potions().entrySet()) {
            PotionEffect existing = player.getPotionEffect(entry.getKey());
            boolean strongerExists = existing != null && (existing.getAmplifier() > entry.getValue()
                    || existing.getAmplifier() == entry.getValue() && existing.getDuration() > POTION_DURATION_TICKS);
            if (!strongerExists) {
                player.addPotionEffect(new PotionEffect(entry.getKey(), POTION_DURATION_TICKS, entry.getValue(),
                        true, false, false));
            }
        }
    }

    private static void setModifier(Player player, Attribute attribute, NamespacedKey key, double amount) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        for (AttributeModifier modifier : instance.getModifiers()) {
            if (modifier.getKey().equals(key)) {
                if (modifier.getAmount() == amount) {
                    return;
                }
                instance.removeModifier(modifier);
                break;
            }
        }
        if (amount != 0) {
            // Transient: never saved with the player, so a removed plugin cannot leave a stuck modifier behind.
            instance.addTransientModifier(new AttributeModifier(key, amount,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1, EquipmentSlotGroup.ANY));
        }
    }
}
