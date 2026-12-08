package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.Need;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Immutable index of the condition definitions from the {@code conditions} section. Safe to read from any thread.
 */
public final class ConditionRegistry {

    private static final String ROOT = "conditions";
    private static final int MAX_SEVERITY = 9;
    private static final int DEFAULT_COLOR = 0xFFAA00;
    private static final double MAX_SECONDS = 86_400.0;
    private static final double MAX_DAMAGE_PER_SECOND = 20.0;

    private final Map<String, ConditionDef> byId;

    private ConditionRegistry(Map<String, ConditionDef> byId) {
        this.byId = Collections.unmodifiableMap(byId);
    }

    /** Parses the section; invalid definitions are skipped with a warning. */
    public static ConditionRegistry parse(ConfigurationSection config, Logger log) {
        Map<String, ConditionDef> result = new LinkedHashMap<>();
        ConfigurationSection root = config.getConfigurationSection(ROOT);
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                ConditionDef def = section == null ? null : parseOne(id, section, log);
                if (def != null) {
                    result.put(id, def);
                }
            }
        }
        dropUnknownSpawns(result, log);
        return new ConditionRegistry(result);
    }

    /** Returns the definition, or {@code null} if the id is unknown. */
    public @Nullable ConditionDef get(String id) {
        return byId.get(id);
    }

    /** Returns every definition in config order. */
    public Collection<ConditionDef> all() {
        return byId.values();
    }

    /** Returns every id in config order. */
    public Set<String> ids() {
        return byId.keySet();
    }

    private static @Nullable ConditionDef parseOne(String id, ConfigurationSection s, Logger log) {
        String path = s.getCurrentPath();
        if (!ConfigReader.ID.matcher(id).matches()) {
            log.warning(path + ": the id must match [a-z0-9_]{1,32}; skipped");
            return null;
        }
        Set<BodyPart> parts = ConfigReader.parts(s, "parts", log);
        if (parts.isEmpty()) {
            log.warning(path + ".parts is empty or invalid; skipped");
            return null;
        }
        List<Stage> stages = parseStages(s.getConfigurationSection("stages"), log);
        if (stages.isEmpty()) {
            log.warning(path + ".stages needs at least stage 1; skipped");
            return null;
        }
        int color = ConfigReader.rgb(s.get("color"));
        Need meter = parseMeter(s, log);
        boolean above = s.getString("meter-mode", "below").equalsIgnoreCase("above");
        List<Double> thresholds = meter == null ? List.of() : meterThresholds(s, above, stages.size(), log);
        if (meter != null && thresholds.isEmpty()) {
            log.warning(path + ".meter-thresholds is missing or invalid; skipped");
            return null;
        }
        return new ConditionDef(id, parts, color < 0 ? DEFAULT_COLOR : color, meter, above, thresholds,
                parseSpawns(s, log), stages);
    }

    private static @Nullable Need parseMeter(ConfigurationSection s, Logger log) {
        String name = s.getString("meter");
        if (name == null) {
            return null;
        }
        try {
            return Need.valueOf(name.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            log.warning(s.getCurrentPath() + ".meter: unknown need '" + name + "'; the condition is not meter driven");
            return null;
        }
    }

    private static List<Double> meterThresholds(ConfigurationSection s, boolean above, int stageCount, Logger log) {
        List<Double> result = new ArrayList<>();
        for (double value : s.getDoubleList("meter-thresholds")) {
            result.add(Math.max(0.0, Math.min(Need.MAX, value)));
        }
        result.sort(above ? null : Collections.reverseOrder());
        if (result.size() > stageCount) {
            log.warning(s.getCurrentPath() + ".meter-thresholds has more entries than stages; extra ones are ignored");
            return List.copyOf(result.subList(0, stageCount));
        }
        return result;
    }

    private static List<Stage> parseStages(@Nullable ConfigurationSection section, Logger log) {
        List<Stage> stages = new ArrayList<>();
        if (section == null) {
            return stages;
        }
        for (int severity = 1; severity <= MAX_SEVERITY; severity++) {
            ConfigurationSection s = section.getConfigurationSection(String.valueOf(severity));
            if (s == null) {
                break;
            }
            stages.add(new Stage(
                    ConfigReader.doubleIn(s, "damage-per-second", 0, 0, MAX_DAMAGE_PER_SECOND, log),
                    ConfigReader.doubleIn(s, "heal-per-second", 0, 0, MAX_DAMAGE_PER_SECOND, log),
                    ConfigReader.doubleIn(s, "escalate-after-seconds", 0, 0, MAX_SECONDS, log),
                    ConfigReader.doubleIn(s, "heal-after-seconds", 0, 0, MAX_SECONDS, log),
                    ConfigReader.modifiers(s, log),
                    ConfigReader.partModifiers(s.getConfigurationSection("part-modifiers"), log)));
        }
        return stages;
    }

    private static List<SpawnRule> parseSpawns(ConfigurationSection s, Logger log) {
        List<SpawnRule> result = new ArrayList<>();
        for (Map<?, ?> map : s.getMapList("spawns")) {
            Object id = map.get("condition");
            if (id == null) {
                log.warning(s.getCurrentPath() + ".spawns: an entry has no 'condition'; skipped");
                continue;
            }
            double after = map.get("after-seconds") instanceof Number n ? n.doubleValue() : 0;
            double chance = map.get("chance") instanceof Number n ? n.doubleValue() : 1.0;
            int severity = map.get("severity") instanceof Number n ? n.intValue() : 1;
            boolean same = !(map.get("part") instanceof String p) || p.equalsIgnoreCase("same");
            result.add(new SpawnRule(id.toString(), Math.max(0, Math.min(MAX_SECONDS, after)),
                    Math.max(0.0, Math.min(1.0, chance)), Math.max(1, Math.min(MAX_SEVERITY, severity)), same));
        }
        return result;
    }

    private static void dropUnknownSpawns(Map<String, ConditionDef> defs, Logger log) {
        for (Map.Entry<String, ConditionDef> entry : new ArrayList<>(defs.entrySet())) {
            ConditionDef def = entry.getValue();
            List<SpawnRule> valid = new ArrayList<>();
            for (SpawnRule rule : def.spawns()) {
                if (defs.containsKey(rule.conditionId())) {
                    valid.add(rule);
                } else {
                    log.warning(ROOT + "." + def.id() + ".spawns: unknown condition '" + rule.conditionId()
                            + "'; the rule is ignored");
                }
            }
            if (valid.size() != def.spawns().size()) {
                defs.put(entry.getKey(), new ConditionDef(def.id(), def.parts(), def.rgb(), def.meter(),
                        def.meterAbove(), def.meterThresholds(), valid, def.stages()));
            }
        }
    }
}
