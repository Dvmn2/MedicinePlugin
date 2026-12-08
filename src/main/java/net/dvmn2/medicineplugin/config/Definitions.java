package net.dvmn2.medicineplugin.config;

import org.bukkit.configuration.ConfigurationSection;

import java.util.logging.Logger;

/**
 * Immutable snapshot of everything defined in {@code config.yml} besides the plain settings. Published through a
 * single {@code volatile} field so that a reload swaps all registries at once.
 *
 * @param conditions condition definitions
 * @param treatments treatment item definitions
 * @param injuries   damage-to-condition rules
 */
public record Definitions(ConditionRegistry conditions, TreatmentRegistry treatments, InjuryRegistry injuries) {

    /** Parses the three registries; they depend on each other, so they are always built together. */
    public static Definitions parse(ConfigurationSection config, Logger log) {
        ConditionRegistry conditions = ConditionRegistry.parse(config, log);
        return new Definitions(conditions, TreatmentRegistry.parse(config, conditions, log),
                InjuryRegistry.parse(config, conditions, log));
    }
}
