package net.dvmn2.medicineplugin.model;

import net.dvmn2.medicineplugin.api.BodyPart;

/**
 * One condition of a player. Immutable; the player's list holds a replacement when it changes.
 *
 * @param id           condition id from {@code config.yml}
 * @param part         the body part it is attached to
 * @param severity     current severity, 1 or more
 * @param ageSeconds   time since it appeared, seconds
 * @param stageSeconds time since the severity last changed, seconds
 * @param spawnedMask  bit {@code i} is set once spawn rule {@code i} has been rolled
 */
public record Condition(String id, BodyPart part, int severity, double ageSeconds, double stageSeconds,
                        int spawnedMask) {

    /** Creates a fresh condition. */
    public static Condition created(String id, BodyPart part, int severity) {
        return new Condition(id, part, severity, 0, 0, 0);
    }

    /** Returns a copy with another severity and a restarted stage timer. */
    public Condition withSeverity(int newSeverity) {
        return new Condition(id, part, newSeverity, ageSeconds, 0, spawnedMask);
    }

    /** Returns a copy with both timers advanced. */
    public Condition advanced(double seconds) {
        return new Condition(id, part, severity, ageSeconds + seconds, stageSeconds + seconds, spawnedMask);
    }

    /** Returns a copy with a spawn rule marked as rolled. */
    public Condition withSpawned(int ruleIndex) {
        return new Condition(id, part, severity, ageSeconds, stageSeconds, spawnedMask | (1 << ruleIndex));
    }

    /** Returns true if this condition has the given id and part. */
    public boolean matches(String otherId, BodyPart otherPart) {
        return id.equals(otherId) && part == otherPart;
    }
}
