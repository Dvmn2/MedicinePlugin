package net.dvmn2.medicineplugin.model;

import net.dvmn2.medicineplugin.MedicineSettings;
import net.dvmn2.medicineplugin.config.ConditionDef;
import net.dvmn2.medicineplugin.config.ConditionRegistry;
import net.dvmn2.medicineplugin.config.EffectRef;
import net.dvmn2.medicineplugin.config.Modifiers;
import net.dvmn2.medicineplugin.config.PotionRef;
import net.dvmn2.medicineplugin.config.Stage;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The combined gameplay effect of every condition of a player, ready to be applied.
 *
 * @param effects        screen effects by name; the strongest request per name wins
 * @param speed          sum of movement speed changes, clamped
 * @param jump           sum of jump strength changes, clamped
 * @param attack         sum of attack damage changes, clamped
 * @param mining         sum of block break speed changes, clamped
 * @param lockedSlots    union of locked inventory slots
 * @param lockedCrafting union of locked crafting cells
 * @param pose           the pose the player must hold
 * @param potions        vanilla effect amplifiers, the highest per type
 */
public record Aggregate(Map<String, EffectRef> effects, double speed, double jump, double attack, double mining,
                        Set<Integer> lockedSlots, Set<Integer> lockedCrafting, PoseKind pose,
                        Map<PotionEffectType, Integer> potions) {

    /** Lowest total attribute change: the attribute drops to zero, never below. */
    private static final double MIN_CHANGE = -1.0;

    /** Highest total attribute change. */
    private static final double MAX_CHANGE = 2.0;

    private static final int LAST_SLOT = 40;
    private static final int FIRST_CRAFTING_CELL = 1;
    private static final int LAST_CRAFTING_CELL = 5;

    public Aggregate {
        effects = Map.copyOf(effects);
        lockedSlots = Set.copyOf(lockedSlots);
        lockedCrafting = Set.copyOf(lockedCrafting);
        potions = Map.copyOf(potions);
    }

    /** Combines the conditions of a player; an unconscious player gets the unconscious profile on top. */
    public static Aggregate of(PlayerHealth health, ConditionRegistry registry, MedicineSettings settings) {
        Builder builder = new Builder();
        for (Condition condition : health.conditions()) {
            ConditionDef def = registry.get(condition.id());
            if (def == null) {
                continue;
            }
            Stage stage = def.stage(condition.severity());
            builder.add(stage.base());
            Modifiers part = stage.partModifiers().get(condition.part());
            if (part != null) {
                builder.add(part);
            }
        }
        if (health.isUnconscious()) {
            builder.unconscious(settings.unconscious().effects());
        }
        return builder.build();
    }

    private static final class Builder {

        private final Map<String, EffectRef> effects = new LinkedHashMap<>();
        private final Map<PotionEffectType, Integer> potions = new HashMap<>();
        private final Set<Integer> slots = new HashSet<>();
        private final Set<Integer> crafting = new HashSet<>();
        private double speed;
        private double jump;
        private double attack;
        private double mining;
        private boolean crawl;
        private boolean unconscious;

        void add(Modifiers modifiers) {
            speed += modifiers.speed();
            jump += modifiers.jump();
            attack += modifiers.attack();
            mining += modifiers.mining();
            slots.addAll(modifiers.lockedSlots());
            crafting.addAll(modifiers.lockedCrafting());
            crawl |= modifiers.crawl();
            for (PotionRef potion : modifiers.potions()) {
                potions.merge(potion.type(), potion.amplifier(), Math::max);
            }
            addEffects(modifiers.effects());
        }

        void unconscious(List<EffectRef> unconsciousEffects) {
            unconscious = true;
            speed = MIN_CHANGE;
            jump = MIN_CHANGE;
            for (int slot = 0; slot <= LAST_SLOT; slot++) {
                slots.add(slot);
            }
            for (int cell = FIRST_CRAFTING_CELL; cell <= LAST_CRAFTING_CELL; cell++) {
                crafting.add(cell);
            }
            addEffects(unconsciousEffects);
        }

        Aggregate build() {
            PoseKind pose = unconscious ? PoseKind.LIE : crawl ? PoseKind.CRAWL : PoseKind.NONE;
            return new Aggregate(effects, clamp(speed), clamp(jump), clamp(attack), clamp(mining), slots, crafting,
                    pose, potions);
        }

        private void addEffects(List<EffectRef> requested) {
            for (EffectRef effect : requested) {
                effects.merge(effect.name(), effect, (a, b) -> b.intensity() > a.intensity() ? b : a);
            }
        }

        private static double clamp(double value) {
            return Math.max(MIN_CHANGE, Math.min(MAX_CHANGE, value));
        }
    }
}
