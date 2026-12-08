package net.dvmn2.medicineplugin.config;

/**
 * A rule that makes a condition cause another one once it is old enough, for example an untreated wound that
 * becomes infected. Each rule fires at most once per condition.
 *
 * @param conditionId  id of the condition to spawn
 * @param afterSeconds age of the source condition at which the rule is rolled, seconds
 * @param chance       probability, 0..1
 * @param severity     severity of the spawned condition
 * @param samePart     whether the spawned condition uses the part of the source; otherwise {@code BODY}
 */
public record SpawnRule(String conditionId, double afterSeconds, double chance, int severity, boolean samePart) {
}
