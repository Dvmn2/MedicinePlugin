package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Small validated readers shared by the registries and the settings. Every bad value logs a warning with its
 * config path and falls back to a default, so a typo never stops the plugin.
 */
public final class ConfigReader {

    /** Allowed condition and treatment ids. */
    public static final Pattern ID = Pattern.compile("[a-z0-9_]{1,32}");

    private static final int MAX_SLOT = 40;
    private static final int MIN_CRAFTING_CELL = 1;
    private static final int MAX_CRAFTING_CELL = 5;
    private static final int MAX_LIST_SIZE = 32;
    private static final int RGB_MASK = 0xFFFFFF;
    private static final int HEX_RADIX = 16;
    private static final int HEX_DIGITS = 6;
    private static final int MAX_AMPLIFIER = 9;
    private static final double MAX_ATTRIBUTE_CHANGE = 4.0;

    private ConfigReader() {
    }

    /** Reads an int and clamps it to a range, warning when it was outside. */
    public static int intIn(ConfigurationSection section, String key, int def, int min, int max, Logger log) {
        int value = section.getInt(key, def);
        if (value < min || value > max) {
            log.warning(section.getCurrentPath() + "." + key + " must be in " + min + ".." + max + ", got "
                    + value + "; using " + def);
            return def;
        }
        return value;
    }

    /** Reads a double and checks a range, warning when it was outside or not finite. */
    public static double doubleIn(ConfigurationSection section, String key, double def, double min, double max,
                                  Logger log) {
        double value = section.getDouble(key, def);
        if (Double.isNaN(value) || value < min || value > max) {
            log.warning(section.getCurrentPath() + "." + key + " must be in " + min + ".." + max + ", got "
                    + value + "; using " + def);
            return def;
        }
        return value;
    }

    /** Parses {@code #RRGGBB} or {@code RRGGBB}; returns {@link EffectRef#DEFAULT_COLOR} if invalid. */
    public static int rgb(Object raw) {
        if (raw == null) {
            return EffectRef.DEFAULT_COLOR;
        }
        String text = raw.toString().trim();
        if (text.startsWith("#")) {
            text = text.substring(1);
        }
        if (text.length() != HEX_DIGITS) {
            return EffectRef.DEFAULT_COLOR;
        }
        try {
            return Integer.parseInt(text, HEX_RADIX) & RGB_MASK;
        } catch (NumberFormatException ex) {
            return EffectRef.DEFAULT_COLOR;
        }
    }

    /** Reads a list of body parts; unknown names are skipped with a warning. */
    public static Set<BodyPart> parts(ConfigurationSection section, String key, Logger log) {
        Set<BodyPart> result = new LinkedHashSet<>();
        for (String name : section.getStringList(key)) {
            BodyPart part = BodyPart.parse(name);
            if (part == null) {
                log.warning(section.getCurrentPath() + "." + key + ": unknown body part '" + name + "'; skipped");
            } else {
                result.add(part);
            }
        }
        return result;
    }

    /** Reads the {@code effects} list of maps {@code effect}, {@code intensity}, {@code color}. */
    public static List<EffectRef> effects(ConfigurationSection section, String key, Logger log) {
        List<EffectRef> result = new ArrayList<>();
        for (Map<?, ?> map : section.getMapList(key)) {
            if (result.size() >= MAX_LIST_SIZE) {
                log.warning(section.getCurrentPath() + "." + key + ": too many effects; the rest is ignored");
                break;
            }
            Object name = map.get("effect");
            if (name == null || name.toString().isBlank()) {
                log.warning(section.getCurrentPath() + "." + key + ": an entry has no 'effect'; skipped");
                continue;
            }
            double intensity = map.get("intensity") instanceof Number number ? number.doubleValue() : 1.0;
            result.add(new EffectRef(name.toString().trim().toLowerCase(Locale.ROOT),
                    (float) Math.max(0.0, Math.min(1.0, intensity)), rgb(map.get("color"))));
        }
        return result;
    }

    /** Reads the {@code potions} list of maps {@code type}, {@code amplifier}. */
    public static List<PotionRef> potions(ConfigurationSection section, String key, Logger log) {
        List<PotionRef> result = new ArrayList<>();
        for (Map<?, ?> map : section.getMapList(key)) {
            Object type = map.get("type");
            PotionEffectType effect = type == null ? null : potionType(type.toString());
            if (effect == null) {
                log.warning(section.getCurrentPath() + "." + key + ": unknown potion type '" + type + "'; skipped");
                continue;
            }
            int amplifier = map.get("amplifier") instanceof Number number ? number.intValue() : 0;
            result.add(new PotionRef(effect, Math.max(0, Math.min(MAX_AMPLIFIER, amplifier))));
        }
        return result;
    }

    /** Reads one modifiers block; a missing section gives {@link Modifiers#EMPTY}. */
    public static Modifiers modifiers(ConfigurationSection section, Logger log) {
        if (section == null) {
            return Modifiers.EMPTY;
        }
        Set<Integer> slots = new LinkedHashSet<>();
        for (int slot : section.getIntegerList("locked-slots")) {
            if (slot < 0 || slot > MAX_SLOT) {
                log.warning(section.getCurrentPath() + ".locked-slots: slot " + slot + " is outside 0..40; skipped");
            } else {
                slots.add(slot);
            }
        }
        Set<Integer> crafting = new LinkedHashSet<>();
        for (int cell : section.getIntegerList("locked-crafting-cells")) {
            if (cell < MIN_CRAFTING_CELL || cell > MAX_CRAFTING_CELL) {
                log.warning(section.getCurrentPath() + ".locked-crafting-cells: cell " + cell
                        + " is outside 1..5; skipped");
            } else {
                crafting.add(cell);
            }
        }
        String pose = section.getString("pose", "none").toLowerCase(Locale.ROOT);
        if (!pose.equals("none") && !pose.equals("crawl")) {
            log.warning(section.getCurrentPath() + ".pose must be 'none' or 'crawl', got '" + pose + "'");
        }
        return new Modifiers(
                doubleIn(section, "speed", 0, -MAX_ATTRIBUTE_CHANGE, MAX_ATTRIBUTE_CHANGE, log),
                doubleIn(section, "jump", 0, -MAX_ATTRIBUTE_CHANGE, MAX_ATTRIBUTE_CHANGE, log),
                doubleIn(section, "attack", 0, -MAX_ATTRIBUTE_CHANGE, MAX_ATTRIBUTE_CHANGE, log),
                doubleIn(section, "mining", 0, -MAX_ATTRIBUTE_CHANGE, MAX_ATTRIBUTE_CHANGE, log),
                slots, crafting, pose.equals("crawl"),
                potions(section, "potions", log), effects(section, "effects", log));
    }

    /** Reads the part-specific modifiers of a stage. */
    public static Map<BodyPart, Modifiers> partModifiers(ConfigurationSection section, Logger log) {
        Map<BodyPart, Modifiers> result = new EnumMap<>(BodyPart.class);
        if (section == null) {
            return result;
        }
        for (String name : section.getKeys(false)) {
            BodyPart part = BodyPart.parse(name);
            if (part == null) {
                log.warning(section.getCurrentPath() + ": unknown body part '" + name + "'; skipped");
                continue;
            }
            result.put(part, modifiers(section.getConfigurationSection(name), log));
        }
        return result;
    }

    private static PotionEffectType potionType(String name) {
        String lower = name.trim().toLowerCase(Locale.ROOT);
        NamespacedKey key = NamespacedKey.fromString(lower.contains(":") ? lower : "minecraft:" + lower);
        return key == null ? null : Registry.EFFECT.get(key);
    }
}
