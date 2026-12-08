package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.List;
import java.util.Set;

/**
 * Maps damage taken by a player to a condition.
 *
 * @param causes            damage causes the rule reacts to
 * @param damagers          entity types that must have dealt the damage; empty means any
 * @param minDamage         smallest damage that triggers the rule, HP
 * @param chance            base probability, 0..1
 * @param chancePerDamage   extra probability per HP of damage
 * @param conditionId       condition to apply
 * @param parts             candidate body parts, one is picked at random
 * @param severityMin       lowest severity
 * @param severityMax       highest severity
 * @param damagePerSeverity HP of damage that add one severity level above the minimum; 0 disables
 */
public record InjuryRule(Set<DamageCause> causes, Set<EntityType> damagers, double minDamage, double chance,
                         double chancePerDamage, String conditionId, List<BodyPart> parts, int severityMin,
                         int severityMax, double damagePerSeverity) {

    public InjuryRule {
        causes = Set.copyOf(causes);
        damagers = Set.copyOf(damagers);
        parts = List.copyOf(parts);
    }
}
