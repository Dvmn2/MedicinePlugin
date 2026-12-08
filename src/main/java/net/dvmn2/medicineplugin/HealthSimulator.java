package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.api.PlayerConditionRemoveEvent;
import net.dvmn2.medicineplugin.config.ConditionDef;
import net.dvmn2.medicineplugin.config.ConditionRegistry;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.SpawnRule;
import net.dvmn2.medicineplugin.config.Stage;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

/**
 * Advances the medical state of a player by a span of time: need meters drain, conditions escalate, heal and spawn
 * other conditions, and the bleed-out timer of an unconscious player runs down. The same code runs once per second
 * for online players and in larger steps to catch up an offline period. Main thread only.
 */
public final class HealthSimulator {

    private static final double SECONDS_PER_MINUTE = 60.0;

    /**
     * Callbacks for changes that other plugins may observe.
     */
    public interface Hooks {

        /** Called after a condition left the state because it healed on its own. */
        void onRemoved(Condition condition, PlayerConditionRemoveEvent.Cause cause);

        /** Called when a spawn rule of {@code source} won its roll; the hook decides if it is applied. */
        void onSpawn(Condition source, SpawnRule rule);
    }

    /**
     * Totals of one simulation span.
     *
     * @param damage   health to remove from the player, HP
     * @param heal     health to give to the player, HP
     * @param bledOut  true if the bleed-out timer of an unconscious player ran out
     */
    public record Result(double damage, double heal, boolean bledOut) {
    }

    private record Spawn(Condition source, SpawnRule rule) {
    }

    private final Supplier<Definitions> definitions;
    private final Supplier<MedicineSettings> settings;
    private final Random random = new Random();

    public HealthSimulator(Supplier<Definitions> definitions, Supplier<MedicineSettings> settings) {
        this.definitions = definitions;
        this.settings = settings;
    }

    /**
     * Advances the state.
     *
     * @param health    the state, changed in place
     * @param seconds   span to simulate, seconds
     * @param sprinting whether the player sprints during the span; drains energy faster
     * @param hooks     observer of removals and spawns
     * @return the health change and the bleed-out flag
     */
    public Result step(PlayerHealth health, double seconds, boolean sprinting, Hooks hooks) {
        MedicineSettings current = settings.get();
        ConditionRegistry conditions = definitions.get().conditions();
        drainNeeds(health, current.needs(), seconds, sprinting);
        syncMeterConditions(health, conditions);
        double damage = 0;
        double heal = 0;
        List<Condition> next = new ArrayList<>(health.conditions().size());
        List<Condition> removed = new ArrayList<>();
        List<Spawn> spawns = new ArrayList<>();
        for (Condition condition : new ArrayList<>(health.conditions())) {
            ConditionDef def = conditions.get(condition.id());
            if (def == null) {
                continue;
            }
            if (def.isMeterDriven()) {
                next.add(condition);
                damage += def.stage(condition.severity()).damagePerSecond() * seconds;
                heal += def.stage(condition.severity()).healPerSecond() * seconds;
                continue;
            }
            Stage stage = def.stage(condition.severity());
            damage += stage.damagePerSecond() * seconds;
            heal += stage.healPerSecond() * seconds;
            Condition updated = progress(condition.advanced(seconds), def, stage, spawns);
            if (updated != null) {
                next.add(updated);
            } else {
                removed.add(condition);
            }
        }
        health.conditions().clear();
        health.conditions().addAll(next);
        // Hooks run after the list is replaced: a listener may read or change the state.
        for (Condition condition : removed) {
            hooks.onRemoved(condition, PlayerConditionRemoveEvent.Cause.NATURAL);
        }
        for (Spawn spawn : spawns) {
            hooks.onSpawn(spawn.source(), spawn.rule());
        }
        return finish(health, current, seconds, damage, heal);
    }

    private Result finish(PlayerHealth health, MedicineSettings current, double seconds, double damage,
                          double heal) {
        if (!health.isUnconscious()) {
            return new Result(damage, heal, false);
        }
        double remaining = health.getBleedoutSeconds() - seconds
                - damage * current.unconscious().bleedoutSecondsPerHp();
        health.setBleedoutSeconds(Math.max(0, remaining));
        return new Result(0, 0, remaining <= 0);
    }

    private void drainNeeds(PlayerHealth health, MedicineSettings.Needs needs, double seconds, boolean sprinting) {
        for (Need need : Need.values()) {
            double drain = needs.drainPerMinute(need) / SECONDS_PER_MINUTE * seconds;
            if (need == Need.ENERGY && sprinting) {
                drain += needs.sprintEnergyDrainPerSecond() * seconds;
            }
            health.setNeed(need, health.getNeed(need) - drain);
        }
    }

    /** Creates, updates or removes the conditions that follow a need meter. Fires no events. */
    private void syncMeterConditions(PlayerHealth health, ConditionRegistry conditions) {
        for (ConditionDef def : conditions.all()) {
            if (!def.isMeterDriven()) {
                continue;
            }
            int severity = def.meterSeverity(health.getNeed(def.meter()));
            Condition existing = health.find(def.id(), BodyPart.BODY);
            if (severity == 0) {
                if (existing != null) {
                    health.conditions().remove(existing);
                }
            } else if (existing == null) {
                health.conditions().add(Condition.created(def.id(), BodyPart.BODY, severity));
            } else if (existing.severity() != severity) {
                health.conditions().set(health.conditions().indexOf(existing), existing.withSeverity(severity));
            }
        }
    }

    /** Applies escalation, natural healing and spawn rules; returns {@code null} when the condition is gone. */
    private Condition progress(Condition condition, ConditionDef def, Stage stage, List<Spawn> spawns) {
        Condition result = condition;
        List<SpawnRule> rules = def.spawns();
        for (int i = 0; i < rules.size(); i++) {
            SpawnRule rule = rules.get(i);
            boolean rolled = (result.spawnedMask() & (1 << i)) != 0;
            if (!rolled && result.ageSeconds() >= rule.afterSeconds()) {
                result = result.withSpawned(i);
                if (random.nextDouble() < rule.chance()) {
                    spawns.add(new Spawn(result, rule));
                }
            }
        }
        if (stage.escalateAfterSeconds() > 0 && result.stageSeconds() >= stage.escalateAfterSeconds()
                && result.severity() < def.maxSeverity()) {
            return result.withSeverity(result.severity() + 1);
        }
        if (stage.healAfterSeconds() > 0 && result.stageSeconds() >= stage.healAfterSeconds()) {
            return result.severity() <= 1 ? null : result.withSeverity(result.severity() - 1);
        }
        return result;
    }
}
