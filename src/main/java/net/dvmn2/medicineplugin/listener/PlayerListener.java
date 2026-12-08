package net.dvmn2.medicineplugin.listener;

import net.dvmn2.medicineplugin.Lang;
import net.dvmn2.medicineplugin.MedicineManager;
import net.dvmn2.medicineplugin.TreatmentManager;
import net.dvmn2.medicineplugin.model.StatePacket;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRegisterChannelEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.plugin.Plugin;

/**
 * Player lifecycle: join, quit, death, respawn and the mod handshake.
 */
public final class PlayerListener implements Listener {

    private final Plugin plugin;
    private final MedicineManager manager;
    private final TreatmentManager treatments;

    public PlayerListener(Plugin plugin, MedicineManager manager, TreatmentManager treatments) {
        this.plugin = plugin;
        this.manager = manager;
        this.treatments = treatments;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        manager.onJoin(event.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        treatments.cancel(event.getPlayer().getUniqueId());
        manager.onQuit(event.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getPlayer();
        treatments.cancel(player.getUniqueId());
        if (manager.consumeBledOut(player.getUniqueId())) {
            event.deathMessage(Lang.get(Lang.Key.BLED_OUT, Bukkit.getConsoleSender(),
                    Placeholder.unparsed("player", player.getName())));
        }
        manager.onDeath(player);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        // The player is fully respawned one tick later; only then can effects and attributes be applied.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline()) {
                manager.onRespawn(player);
            }
        });
    }

    @EventHandler
    public void onRegisterChannel(PlayerRegisterChannelEvent event) {
        if (StatePacket.CHANNEL.equals(event.getChannel())) {
            manager.onModRegistered(event.getPlayer());
        }
    }
}
