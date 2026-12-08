package net.dvmn2.medicineplugin.config;

/**
 * A screen effect requested by a condition: the PostEffectControl effect name, its strength and color.
 *
 * @param name      effect or preset name known to PostEffectControlPlugin
 * @param intensity strength, 0..1
 * @param rgb       color as 0xRRGGBB, or {@link #DEFAULT_COLOR} for the effect's own color
 */
public record EffectRef(String name, float intensity, int rgb) {

    /** Marker for "no color override". */
    public static final int DEFAULT_COLOR = -1;
}
