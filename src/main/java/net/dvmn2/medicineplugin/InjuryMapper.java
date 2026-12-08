package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.PlayerConditionApplyEvent;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.InjuryRule;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.projectiles.ProjectileSource;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Turns damage taken by a player into conditions according to the {@code injuries} rules. Main thread only.
 */
public final class InjuryMapper {

    private final Supplier<Definitions> definitions;
    private final Supplier<MedicineSettings> settings;
    private final MedicineManager manager;
    private final Random random = new Random();

    public InjuryMapper(Supplier<Definitions> definitions, Supplier<MedicineSettings> settings,
                        MedicineManager manager) {
        this.definitions = definitions;
        this.settings = settings;
        this.manager = manager;
    }

    /**
     * Rolls every matching rule for one hit.
     *
     * @param player  the player who took damage
     * @param cause   the damage cause
     * @param source  the entity that dealt the damage, a projectile or {@code null}
     * @param damage  final damage, HP
     */
    public void onDamage(Player player, DamageCause cause, @Nullable Entity source, double damage) {
        double protection = armorProtection(player);
        for (InjuryRule rule : definitions.get().injuries().rules()) {
            if (!rule.causes().contains(cause) || damage < rule.minDamage() || !matchesSource(rule, source)) {
                continue;
            }
            double chance = (rule.chance() + rule.chancePerDamage() * damage) * (1.0 - protection);
            if (random.nextDouble() < chance) {
                applyRule(player, rule, damage);
            }
        }
    }

    private void applyRule(Player player, InjuryRule rule, double damage) {
        List<BodyPart> parts = rule.parts();
        BodyPart part = parts.get(random.nextInt(parts.size()));
        int severity = rule.severityMin();
        if (rule.damagePerSeverity() > 0) {
            severity += (int) (damage / rule.damagePerSeverity());
        }
        manager.apply(player.getUniqueId(), rule.conditionId(), part, Math.min(severity, rule.severityMax()),
                PlayerConditionApplyEvent.Cause.DAMAGE);
    }

    private static boolean matchesSource(InjuryRule rule, @Nullable Entity source) {
        if (rule.damagers().isEmpty()) {
            return true;
        }
        if (source == null) {
            return false;
        }
        if (rule.damagers().contains(source.getType())) {
            return true;
        }
        if (source instanceof Projectile projectile) {
            ProjectileSource shooter = projectile.getShooter();
            return shooter instanceof Entity entity && rule.damagers().contains(entity.getType());
        }
        return false;
    }

    private double armorProtection(Player player) {
        AttributeInstance armor = player.getAttribute(Attribute.ARMOR);
        double points = armor == null ? 0 : armor.getValue();
        return Math.min(1.0, points * settings.get().armorChanceReductionPerPoint());
    }
}
