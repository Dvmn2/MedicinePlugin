package net.dvmn2.medicineplugin.api;

/**
 * Read-only snapshot of one condition of a player.
 *
 * @param id         condition id from {@code config.yml}
 * @param part       the body part the condition is attached to
 * @param severity   current severity, 1 or more
 * @param ageSeconds time since the condition appeared, seconds
 */
public record ConditionView(String id, BodyPart part, int severity, int ageSeconds) {
}
