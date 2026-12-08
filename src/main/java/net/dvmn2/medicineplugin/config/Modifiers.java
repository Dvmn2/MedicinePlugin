package net.dvmn2.medicineplugin.config;

import java.util.List;
import java.util.Set;

/**
 * What a condition stage does to the player. Attribute values are additive fractions: {@code -0.2} for
 * {@code speed} means 20% slower, the contributions of all conditions are summed.
 *
 * @param speed          movement speed change
 * @param jump           jump strength change
 * @param attack         attack damage change
 * @param mining         block break speed change
 * @param lockedSlots    PlayerInventory slots (0..40) that cannot be used
 * @param lockedCrafting personal crafting grid cells (1..5) that cannot be used
 * @param crawl          whether the player is forced to crawl
 * @param potions        vanilla potion effects
 * @param effects        screen effects
 */
public record Modifiers(double speed, double jump, double attack, double mining, Set<Integer> lockedSlots,
                        Set<Integer> lockedCrafting, boolean crawl, List<PotionRef> potions,
                        List<EffectRef> effects) {

    /** Modifiers that change nothing. */
    public static final Modifiers EMPTY = new Modifiers(0, 0, 0, 0, Set.of(), Set.of(), false, List.of(), List.of());

    public Modifiers {
        lockedSlots = Set.copyOf(lockedSlots);
        lockedCrafting = Set.copyOf(lockedCrafting);
        potions = List.copyOf(potions);
        effects = List.copyOf(effects);
    }
}
