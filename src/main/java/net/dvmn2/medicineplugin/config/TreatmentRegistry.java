package net.dvmn2.medicineplugin.config;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Immutable index of the treatment items from the {@code treatments} section. Safe to read from any thread.
 */
public final class TreatmentRegistry {

    private static final String ROOT = "treatments";
    private static final int MAX_SEVERITY = 9;
    private static final int MAX_PER_USE = 8;
    private static final double MAX_USE_SECONDS = 60.0;

    private final Map<String, TreatmentDef> byId;

    private TreatmentRegistry(Map<String, TreatmentDef> byId) {
        this.byId = Collections.unmodifiableMap(byId);
    }

    /** Parses the section; invalid entries are skipped with a warning. */
    public static TreatmentRegistry parse(ConfigurationSection config, ConditionRegistry conditions, Logger log) {
        Map<String, TreatmentDef> result = new LinkedHashMap<>();
        ConfigurationSection root = config.getConfigurationSection(ROOT);
        if (root != null) {
            for (String id : root.getKeys(false)) {
                ConfigurationSection section = root.getConfigurationSection(id);
                TreatmentDef def = section == null ? null : parseOne(id, section, conditions, log);
                if (def != null) {
                    result.put(id, def);
                }
            }
        }
        return new TreatmentRegistry(result);
    }

    /** Returns the definition, or {@code null} if the id is unknown. */
    public @Nullable TreatmentDef get(String id) {
        return byId.get(id);
    }

    /** Returns every id in config order. */
    public Set<String> ids() {
        return byId.keySet();
    }

    private static @Nullable TreatmentDef parseOne(String id, ConfigurationSection s, ConditionRegistry conditions,
                                                   Logger log) {
        String path = s.getCurrentPath();
        if (!ConfigReader.ID.matcher(id).matches()) {
            log.warning(path + ": the id must match [a-z0-9_]{1,32}; skipped");
            return null;
        }
        Material material = Material.matchMaterial(s.getString("material", ""));
        if (material == null || !material.isItem() || material.isAir()) {
            log.warning(path + ".material is missing or not an item; skipped");
            return null;
        }
        NamespacedKey model = null;
        String modelText = s.getString("item-model");
        if (modelText != null) {
            model = NamespacedKey.fromString(modelText.toLowerCase(Locale.ROOT));
            if (model == null) {
                log.warning(path + ".item-model '" + modelText + "' is not a valid key; ignored");
            }
        }
        List<HealRule> heals = parseHeals(s, conditions, log);
        boolean revives = s.getBoolean("revives", false);
        if (heals.isEmpty() && !revives) {
            log.warning(path + " heals nothing and does not revive; skipped");
            return null;
        }
        return new TreatmentDef(id, material, s.getString("display-name", id), s.getStringList("lore"), model,
                ConfigReader.doubleIn(s, "use-seconds", 3, 0, MAX_USE_SECONDS, log),
                s.getBoolean("self", true), s.getBoolean("others", true), s.getBoolean("consume", true), revives,
                ConfigReader.intIn(s, "max-per-use", 1, 1, MAX_PER_USE, log), heals);
    }

    private static List<HealRule> parseHeals(ConfigurationSection s, ConditionRegistry conditions, Logger log) {
        List<HealRule> result = new ArrayList<>();
        for (Map<?, ?> map : s.getMapList("heals")) {
            Object id = map.get("condition");
            ConditionDef def = id == null ? null : conditions.get(id.toString());
            if (def == null || def.isMeterDriven()) {
                log.warning(s.getCurrentPath() + ".heals: '" + id + "' is unknown or meter driven; skipped");
                continue;
            }
            int max = map.get("max-severity") instanceof Number n ? n.intValue() : MAX_SEVERITY;
            boolean remove = !"reduce".equals(String.valueOf(map.get("action")).toLowerCase(Locale.ROOT));
            result.add(new HealRule(def.id(), Math.max(1, Math.min(MAX_SEVERITY, max)), remove));
        }
        return result;
    }
}
