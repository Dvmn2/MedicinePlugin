package net.dvmn2.medicineplugin.storage;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.config.ConfigReader;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Reads and writes {@code players.yml}. Serialising happens on the main thread, the file write on an async task.
 *
 * <pre>
 * version: 1
 * players:
 *   &lt;uuid&gt;:
 *     satiety: 80.0
 *     hydration: 80.0
 *     energy: 80.0
 *     last-seen: 1700000000000      # epoch milliseconds
 *     unconscious: false
 *     bleedout-seconds: 0.0
 *     effects: [vignette]            # screen effects granted by the plugin
 *     conditions:
 *       - {id: bleeding, part: LEFT_ARM, severity: 1, age: 12.0, stage: 12.0, spawned: 0}
 * </pre>
 */
public final class HealthStore {

    private static final int VERSION = 1;
    private static final String FILE_NAME = "players.yml";
    private static final int MAX_CONDITIONS_PER_PLAYER = 64;
    private static final int MAX_EFFECTS_PER_PLAYER = 64;
    private static final int MAX_SEVERITY = 9;
    private static final int MAX_NAME_LENGTH = 64;
    private static final double MAX_SECONDS = 1.0e9;

    private final Plugin plugin;
    private final Logger log;
    private final File file;
    private final Object writeLock = new Object();

    public HealthStore(Plugin plugin) {
        this.plugin = plugin;
        this.log = plugin.getLogger();
        this.file = new File(plugin.getDataFolder(), FILE_NAME);
    }

    /** Reads every stored player. Invalid entries are skipped with a warning. */
    public Map<UUID, PlayerHealth> load(double defaultNeed) {
        Map<UUID, PlayerHealth> result = new HashMap<>();
        if (!file.isFile()) {
            return result;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        if (yaml.getInt("version", VERSION) > VERSION) {
            log.warning(FILE_NAME + " was written by a newer version; unknown fields are ignored");
        }
        ConfigurationSection players = yaml.getConfigurationSection("players");
        if (players == null) {
            return result;
        }
        for (String key : players.getKeys(false)) {
            UUID uuid = parseUuid(key);
            ConfigurationSection section = players.getConfigurationSection(key);
            if (uuid == null || section == null) {
                log.warning(FILE_NAME + ": invalid player entry '" + key + "'; skipped");
                continue;
            }
            result.put(uuid, readPlayer(key, section, defaultNeed));
        }
        return result;
    }

    /** Builds the file text from the current state. Main thread. */
    public String serialize(Map<UUID, PlayerHealth> states) {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("version", VERSION);
        for (Map.Entry<UUID, PlayerHealth> entry : states.entrySet()) {
            writePlayer(yaml.createSection("players." + entry.getKey()), entry.getValue());
        }
        return yaml.saveToString();
    }

    /** Writes the text on an async task. */
    public void writeAsync(String text) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> write(text));
    }

    /** Writes the text on the calling thread; used on shutdown. */
    public void writeSync(String text) {
        write(text);
    }

    private void write(String text) {
        synchronized (writeLock) {
            try {
                AtomicWriter.write(file.toPath(), text);
            } catch (IOException ex) {
                log.log(Level.SEVERE, "Could not write " + FILE_NAME, ex);
            }
        }
    }

    private PlayerHealth readPlayer(String key, ConfigurationSection s, double defaultNeed) {
        PlayerHealth health = new PlayerHealth(defaultNeed, s.getLong("last-seen", System.currentTimeMillis()));
        for (Need need : Need.values()) {
            double value = s.getDouble(need.name().toLowerCase(Locale.ROOT), defaultNeed);
            health.setNeed(need, Double.isNaN(value) ? defaultNeed : value);
        }
        double bleedout = s.getDouble("bleedout-seconds", 0);
        if (s.getBoolean("unconscious", false)) {
            health.setUnconscious(Math.max(0, Math.min(MAX_SECONDS, bleedout)));
        }
        for (String name : s.getStringList("effects")) {
            if (health.appliedEffects().size() < MAX_EFFECTS_PER_PLAYER && name.length() <= MAX_NAME_LENGTH) {
                health.appliedEffects().add(name);
            }
        }
        readConditions(key, s.getMapList("conditions"), health);
        return health;
    }

    private void readConditions(String key, List<Map<?, ?>> maps, PlayerHealth health) {
        for (Map<?, ?> map : maps) {
            if (health.conditions().size() >= MAX_CONDITIONS_PER_PLAYER) {
                log.warning(FILE_NAME + ": player " + key + " has too many conditions; the rest is ignored");
                return;
            }
            Object id = map.get("id");
            BodyPart part = BodyPart.parse(String.valueOf(map.get("part")));
            if (id == null || !ConfigReader.ID.matcher(id.toString()).matches() || part == null) {
                log.warning(FILE_NAME + ": player " + key + " has an invalid condition; skipped");
                continue;
            }
            int severity = Math.max(1, Math.min(MAX_SEVERITY, intOf(map.get("severity"), 1)));
            health.conditions().add(new Condition(id.toString(), part, severity,
                    secondsOf(map.get("age")), secondsOf(map.get("stage")), intOf(map.get("spawned"), 0)));
        }
    }

    private void writePlayer(ConfigurationSection s, PlayerHealth health) {
        for (Need need : Need.values()) {
            s.set(need.name().toLowerCase(Locale.ROOT), health.getNeed(need));
        }
        s.set("last-seen", health.getLastSeenMillis());
        s.set("unconscious", health.isUnconscious());
        s.set("bleedout-seconds", health.getBleedoutSeconds());
        s.set("effects", List.copyOf(health.appliedEffects()));
        List<Map<String, Object>> list = new ArrayList<>();
        for (Condition c : health.conditions()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", c.id());
            map.put("part", c.part().name());
            map.put("severity", c.severity());
            map.put("age", c.ageSeconds());
            map.put("stage", c.stageSeconds());
            map.put("spawned", c.spawnedMask());
            list.add(map);
        }
        s.set("conditions", list);
    }

    private static @Nullable UUID parseUuid(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static int intOf(Object raw, int def) {
        return raw instanceof Number number ? number.intValue() : def;
    }

    private static double secondsOf(Object raw) {
        double value = raw instanceof Number number ? number.doubleValue() : 0;
        return Double.isNaN(value) ? 0 : Math.max(0, Math.min(MAX_SECONDS, value));
    }
}
