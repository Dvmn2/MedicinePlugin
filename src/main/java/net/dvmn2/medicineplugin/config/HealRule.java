package net.dvmn2.medicineplugin.config;

/**
 * What a treatment does to one kind of condition.
 *
 * @param conditionId condition id the rule applies to
 * @param maxSeverity highest severity the treatment can handle
 * @param remove      true to remove the condition, false to lower its severity by one
 */
public record HealRule(String conditionId, int maxSeverity, boolean remove) {
}
