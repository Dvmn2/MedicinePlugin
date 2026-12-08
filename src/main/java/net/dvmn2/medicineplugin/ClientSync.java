package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.config.ConditionDef;
import net.dvmn2.medicineplugin.config.ConditionRegistry;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import net.dvmn2.medicineplugin.model.StatePacket;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Sends the visual state to players that have the Medicine mod. Players without the mod get nothing.
 * Identical packets are not repeated. Main thread only.
 */
public final class ClientSync {

    private final Plugin plugin;
    private final Supplier<Definitions> definitions;
    private final Supplier<MedicineSettings> settings;
    private final Map<UUID, byte[]> lastSent = new HashMap<>();

    public ClientSync(Plugin plugin, Supplier<Definitions> definitions, Supplier<MedicineSettings> settings) {
        this.plugin = plugin;
        this.definitions = definitions;
        this.settings = settings;
    }

    /** Registers the outgoing channel. */
    public void start() {
        plugin.getServer().getMessenger().registerOutgoingPluginChannel(plugin, StatePacket.CHANNEL);
    }

    /** Unregisters the channel and forgets every player. */
    public void shutdown() {
        plugin.getServer().getMessenger().unregisterOutgoingPluginChannel(plugin, StatePacket.CHANNEL);
        lastSent.clear();
    }

    /** Returns true if the client of the player listens to the channel, which means the mod is installed. */
    public boolean hasMod(Player player) {
        return player.getListeningPluginChannels().contains(StatePacket.CHANNEL);
    }

    /**
     * Sends the state if the player has the mod and it changed since the last packet.
     *
     * @param force send even if the content is unchanged, e.g. right after the mod registered the channel
     */
    public void send(Player player, PlayerHealth health, boolean force) {
        if (!hasMod(player)) {
            return;
        }
        byte[] bytes = build(health).encode();
        byte[] previous = lastSent.put(player.getUniqueId(), bytes);
        if (force || previous == null || !Arrays.equals(previous, bytes)) {
            player.sendPluginMessage(plugin, StatePacket.CHANNEL, bytes);
        }
    }

    /** Forgets what was sent to the player. */
    public void forget(UUID playerId) {
        lastSent.remove(playerId);
    }

    private StatePacket build(PlayerHealth health) {
        ConditionRegistry registry = definitions.get().conditions();
        List<Condition> sorted = new ArrayList<>(health.conditions());
        sorted.sort(Comparator.comparingInt(Condition::severity).reversed());
        List<StatePacket.Entry> entries = new ArrayList<>();
        for (Condition condition : sorted) {
            ConditionDef def = registry.get(condition.id());
            if (def != null && entries.size() < StatePacket.MAX_CONDITIONS) {
                entries.add(new StatePacket.Entry(condition.id(), condition.part().ordinal(),
                        condition.severity(), def.rgb()));
            }
        }
        boolean down = health.isUnconscious();
        return new StatePacket(
                (int) Math.round(health.getNeed(Need.SATIETY)),
                (int) Math.round(health.getNeed(Need.HYDRATION)),
                (int) Math.round(health.getNeed(Need.ENERGY)),
                down ? Math.max(1, (int) Math.ceil(health.getBleedoutSeconds())) : 0,
                down ? (int) Math.ceil(settings.get().unconscious().bleedoutSeconds()) : 0,
                entries);
    }
}
