package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.EntityType;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Immutable list of the damage-to-condition rules from the {@code injuries} section. Safe to read from any thread.
 */
public final class InjuryRegistry {

    private static final String ROOT = "injuries";
    private static final int MAX_SEVERITY = 9;
    private static final double MAX_DAMAGE = 1000.0;

    private final List<InjuryRule> rules;

    private InjuryRegistry(List<InjuryRule> rules) {
        this.rules = List.copyOf(rules);
    }

    /** Parses the section; invalid rules are skipped with a warning. */
    public static InjuryRegistry parse(ConfigurationSection config, ConditionRegistry conditions, Logger log) {
        List<InjuryRule> result = new ArrayList<>();
        int index = 0;
        for (Map<?, ?> map : config.getMapList(ROOT)) {
            InjuryRule rule = parseOne(ROOT + "[" + index + "]", map, conditions, log);
            if (rule != null) {
                result.add(rule);
            }
            index++;
        }
        return new InjuryRegistry(result);
    }

    /** Returns the rules in config order. */
    public List<InjuryRule> rules() {
        return rules;
    }

    private static InjuryRule parseOne(String path, Map<?, ?> map, ConditionRegistry conditions, Logger log) {
        Object id = map.get("condition");
        ConditionDef def = id == null ? null : conditions.get(id.toString());
        if (def == null || def.isMeterDriven()) {
            log.warning(path + ".condition '" + id + "' is unknown or meter driven; rule skipped");
            return null;
        }
        Set<DamageCause> causes = causes(path, map.get("causes"), log);
        if (causes.isEmpty()) {
            log.warning(path + ".causes is empty or invalid; rule skipped");
            return null;
        }
        List<BodyPart> parts = new ArrayList<>();
        for (Object name : list(map.get("parts"))) {
            BodyPart part = BodyPart.parse(String.valueOf(name));
            if (part != null && def.parts().contains(part)) {
                parts.add(part);
            } else {
                log.warning(path + ".parts: '" + name + "' is unknown or not allowed for " + def.id() + "; skipped");
            }
        }
        if (parts.isEmpty()) {
            log.warning(path + ".parts is empty; rule skipped");
            return null;
        }
        int min = clamp(integer(map.get("severity-min"), 1), 1, def.maxSeverity());
        int max = clamp(integer(map.get("severity-max"), min), min, Math.min(MAX_SEVERITY, def.maxSeverity()));
        return new InjuryRule(causes, damagers(path, map.get("damagers"), log),
                number(map.get("min-damage"), 0), number(map.get("chance"), 1.0),
                number(map.get("chance-per-damage"), 0), def.id(), parts, min, max,
                number(map.get("damage-per-severity"), 0));
    }

    private static Set<DamageCause> causes(String path, Object raw, Logger log) {
        Set<DamageCause> result = EnumSet.noneOf(DamageCause.class);
        for (Object name : list(raw)) {
            try {
                result.add(DamageCause.valueOf(String.valueOf(name).toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException ex) {
                log.warning(path + ".causes: unknown damage cause '" + name + "'; skipped");
            }
        }
        return result;
    }

    private static Set<EntityType> damagers(String path, Object raw, Logger log) {
        Set<EntityType> result = new LinkedHashSet<>();
        for (Object name : list(raw)) {
            String lower = String.valueOf(name).toLowerCase(Locale.ROOT);
            NamespacedKey key = NamespacedKey.fromString(lower.contains(":") ? lower : "minecraft:" + lower);
            EntityType type = key == null ? null : Registry.ENTITY_TYPE.get(key);
            if (type == null) {
                log.warning(path + ".damagers: unknown entity type '" + name + "'; skipped");
            } else {
                result.add(type);
            }
        }
        return result;
    }

    private static List<?> list(Object raw) {
        return raw instanceof List<?> list ? list : List.of();
    }

    private static double number(Object raw, double def) {
        double value = raw instanceof Number n ? n.doubleValue() : def;
        return Double.isNaN(value) ? def : Math.max(0, Math.min(MAX_DAMAGE, value));
    }

    private static int integer(Object raw, int def) {
        return raw instanceof Number n ? n.intValue() : def;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }
}
