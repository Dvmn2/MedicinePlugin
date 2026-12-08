package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;

import java.util.Map;

/**
 * One severity level of a condition.
 *
 * @param damagePerSecond    health lost per second, HP
 * @param healPerSecond      health regained per second, HP
 * @param escalateAfterSeconds time in this stage after which severity grows by one, seconds; 0 never
 * @param healAfterSeconds   time in this stage after which severity drops by one, seconds; 0 never
 * @param base               modifiers applied whatever the body part is
 * @param partModifiers      extra modifiers for a specific body part
 */
public record Stage(double damagePerSecond, double healPerSecond, double escalateAfterSeconds,
                    double healAfterSeconds, Modifiers base, Map<BodyPart, Modifiers> partModifiers) {

    public Stage {
        partModifiers = Map.copyOf(partModifiers);
    }
}
