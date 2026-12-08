package net.dvmn2.medicineplugin.config;

import org.bukkit.potion.PotionEffectType;

/**
 * A vanilla potion effect kept on the player while a condition is active.
 *
 * @param type      the effect type
 * @param amplifier amplifier, 0 is level I
 */
public record PotionRef(PotionEffectType type, int amplifier) {
}
