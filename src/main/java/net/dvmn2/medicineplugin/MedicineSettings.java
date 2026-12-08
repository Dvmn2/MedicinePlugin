package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.config.ConfigReader;
import net.dvmn2.medicineplugin.config.EffectRef;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Logger;

/**
 * Immutable snapshot of {@code settings}, {@code needs} and {@code unconscious} from {@code config.yml}.
 * The condition, treatment and injury definitions live in their registries.
 *
 * @param language                 message language: {@code ru}, {@code en} or {@code auto}
 * @param saveIntervalSeconds      how often the player data is written, seconds
 * @param offlineMultiplier        speed of the progression while a player is offline, 0..1
 * @param offlineMaxHours          offline time that is simulated at most, hours
 * @param offlineGraceSeconds      bleed-out time left to a player who would have died offline, seconds
 * @param respawnMeterValue        value of every need meter after respawn
 * @param clearOnDeath             whether death removes every condition
 * @param replaceVanillaHunger     whether the vanilla food bar follows the satiety meter
 * @param armorChanceReductionPerPoint injury chance removed per armor point, 0..1
 * @param respectTotems            whether a totem of undying in hand prevents falling unconscious
 * @param needs                    meter settings
 * @param unconscious              unconscious state settings
 */
public record MedicineSettings(String language, int saveIntervalSeconds, double offlineMultiplier,
                               int offlineMaxHours, int offlineGraceSeconds, double respawnMeterValue,
                               boolean clearOnDeath, boolean replaceVanillaHunger,
                               double armorChanceReductionPerPoint, boolean respectTotems, Needs needs,
                               Unconscious unconscious) {

    /**
     * Need meter settings.
     *
     * @param satietyDrainPerMinute      satiety lost per minute
     * @param hydrationDrainPerMinute    hydration lost per minute
     * @param energyDrainPerMinute       energy lost per minute
     * @param sprintEnergyDrainPerSecond extra energy lost per second of sprinting
     * @param nutritionToSatiety         satiety gained per point of food nutrition
     * @param sleepEnergyRestore         energy gained by leaving a bed
     * @param drinks                     hydration gained by consuming a material
     */
    public record Needs(double satietyDrainPerMinute, double hydrationDrainPerMinute, double energyDrainPerMinute,
                        double sprintEnergyDrainPerSecond, double nutritionToSatiety, double sleepEnergyRestore,
                        Map<Material, Double> drinks) {

        public Needs {
            drinks = Map.copyOf(drinks);
        }

        /** Returns the drain of a meter per minute, without sprinting. */
        public double drainPerMinute(Need need) {
            return switch (need) {
                case SATIETY -> satietyDrainPerMinute;
                case HYDRATION -> hydrationDrainPerMinute;
                case ENERGY -> energyDrainPerMinute;
            };
        }
    }

    /**
     * Unconscious state settings.
     *
     * @param enabled              whether lethal damage makes a player unconscious instead of killing
     * @param healthHp             health a player keeps while unconscious, HP
     * @param reviveHealthHp       health after a revive, HP
     * @param bleedoutSeconds      time before an unconscious player dies, seconds
     * @param bleedoutSecondsPerHp bleed-out time lost per HP of damage, seconds
     * @param cprSeconds           time to revive with empty hands, seconds; 0 turns it off
     * @param mobsIgnore           whether hostile mobs stop targeting an unconscious player
     * @param effects              screen effects shown while unconscious
     */
    public record Unconscious(boolean enabled, double healthHp, double reviveHealthHp, double bleedoutSeconds,
                              double bleedoutSecondsPerHp, double cprSeconds, boolean mobsIgnore,
                              List<EffectRef> effects) {

        public Unconscious {
            effects = List.copyOf(effects);
        }
    }

    private static final String ROOT = "settings";
    private static final String NEEDS = "needs";
    private static final String UNCONSCIOUS = "unconscious";
    private static final int DEFAULT_SAVE_INTERVAL_SECONDS = 30;
    private static final int MAX_SAVE_INTERVAL_SECONDS = 600;
    private static final int DEFAULT_OFFLINE_MAX_HOURS = 24;
    private static final int MAX_OFFLINE_HOURS = 720;
    private static final int DEFAULT_OFFLINE_GRACE_SECONDS = 30;
    private static final int MAX_GRACE_SECONDS = 600;
    private static final double DEFAULT_RESPAWN_VALUE = 80.0;
    private static final double DEFAULT_ARMOR_REDUCTION = 0.02;
    private static final double MAX_ARMOR_REDUCTION = 0.1;
    private static final double MAX_DRAIN_PER_MINUTE = 100.0;
    private static final double DEFAULT_SATIETY_DRAIN = 1.0;
    private static final double DEFAULT_HYDRATION_DRAIN = 1.5;
    private static final double DEFAULT_ENERGY_DRAIN = 0.5;
    private static final double DEFAULT_SPRINT_DRAIN = 0.15;
    private static final double DEFAULT_NUTRITION_TO_SATIETY = 4.0;
    private static final double DEFAULT_SLEEP_RESTORE = 60.0;
    private static final double MAX_HP = 20.0;
    private static final double DEFAULT_DOWN_HP = 2.0;
    private static final double DEFAULT_REVIVE_HP = 6.0;
    private static final double DEFAULT_BLEEDOUT_SECONDS = 120.0;
    private static final double MAX_BLEEDOUT_SECONDS = 3600.0;
    private static final double DEFAULT_BLEEDOUT_PER_HP = 5.0;
    private static final double MAX_BLEEDOUT_PER_HP = 60.0;
    private static final double DEFAULT_CPR_SECONDS = 8.0;
    private static final double MAX_CPR_SECONDS = 60.0;

    /** Reads the snapshot; bad values log a warning and fall back to the defaults. */
    public static MedicineSettings parse(ConfigurationSection config, Logger log) {
        ConfigurationSection s = section(config, ROOT);
        return new MedicineSettings(
                s.getString("language", "auto"),
                ConfigReader.intIn(s, "save-interval-seconds", DEFAULT_SAVE_INTERVAL_SECONDS, 5,
                        MAX_SAVE_INTERVAL_SECONDS, log),
                ConfigReader.doubleIn(s, "offline-progress-multiplier", 1.0, 0.0, 1.0, log),
                ConfigReader.intIn(s, "offline-max-hours", DEFAULT_OFFLINE_MAX_HOURS, 0, MAX_OFFLINE_HOURS, log),
                ConfigReader.intIn(s, "offline-grace-seconds", DEFAULT_OFFLINE_GRACE_SECONDS, 1,
                        MAX_GRACE_SECONDS, log),
                ConfigReader.doubleIn(s, "respawn-meter-value", DEFAULT_RESPAWN_VALUE, 0.0, Need.MAX, log),
                s.getBoolean("clear-on-death", true),
                s.getBoolean("replace-vanilla-hunger", true),
                ConfigReader.doubleIn(s, "armor-chance-reduction-per-point", DEFAULT_ARMOR_REDUCTION, 0.0,
                        MAX_ARMOR_REDUCTION, log),
                s.getBoolean("respect-totems", true),
                parseNeeds(section(config, NEEDS), log),
                parseUnconscious(section(config, UNCONSCIOUS), log));
    }

    private static Needs parseNeeds(ConfigurationSection s, Logger log) {
        return new Needs(
                ConfigReader.doubleIn(s, "satiety-drain-per-minute", DEFAULT_SATIETY_DRAIN, 0,
                        MAX_DRAIN_PER_MINUTE, log),
                ConfigReader.doubleIn(s, "hydration-drain-per-minute", DEFAULT_HYDRATION_DRAIN, 0,
                        MAX_DRAIN_PER_MINUTE, log),
                ConfigReader.doubleIn(s, "energy-drain-per-minute", DEFAULT_ENERGY_DRAIN, 0,
                        MAX_DRAIN_PER_MINUTE, log),
                ConfigReader.doubleIn(s, "sprint-energy-drain-per-second", DEFAULT_SPRINT_DRAIN, 0,
                        MAX_DRAIN_PER_MINUTE, log),
                ConfigReader.doubleIn(s, "nutrition-to-satiety", DEFAULT_NUTRITION_TO_SATIETY, 0, Need.MAX, log),
                ConfigReader.doubleIn(s, "sleep-energy-restore", DEFAULT_SLEEP_RESTORE, 0, Need.MAX, log),
                parseDrinks(s.getConfigurationSection("drinks"), log));
    }

    private static Map<Material, Double> parseDrinks(ConfigurationSection s, Logger log) {
        Map<Material, Double> drinks = new EnumMap<>(Material.class);
        if (s == null) {
            return drinks;
        }
        for (String name : s.getKeys(false)) {
            Material material = Material.matchMaterial(name.toUpperCase(Locale.ROOT));
            double value = s.getDouble(name, -1);
            if (material == null || value < 0 || value > Need.MAX) {
                log.warning(s.getCurrentPath() + "." + name + " must be a material with a value in 0..100; skipped");
            } else {
                drinks.put(material, value);
            }
        }
        return drinks;
    }

    private static Unconscious parseUnconscious(ConfigurationSection s, Logger log) {
        return new Unconscious(
                s.getBoolean("enabled", true),
                ConfigReader.doubleIn(s, "health-hp", DEFAULT_DOWN_HP, 1.0, MAX_HP, log),
                ConfigReader.doubleIn(s, "revive-health-hp", DEFAULT_REVIVE_HP, 1.0, MAX_HP, log),
                ConfigReader.doubleIn(s, "bleedout-seconds", DEFAULT_BLEEDOUT_SECONDS, 5.0,
                        MAX_BLEEDOUT_SECONDS, log),
                ConfigReader.doubleIn(s, "bleedout-seconds-per-hp", DEFAULT_BLEEDOUT_PER_HP, 0.0,
                        MAX_BLEEDOUT_PER_HP, log),
                ConfigReader.doubleIn(s, "cpr-seconds", DEFAULT_CPR_SECONDS, 0.0, MAX_CPR_SECONDS, log),
                s.getBoolean("mobs-ignore", true),
                ConfigReader.effects(s, "effects", log));
    }

    private static ConfigurationSection section(ConfigurationSection config, String name) {
        ConfigurationSection s = config.getConfigurationSection(name);
        return s != null ? s : config.createSection(name);
    }
}
