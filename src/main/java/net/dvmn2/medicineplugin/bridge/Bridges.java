package net.dvmn2.medicineplugin.bridge;

import net.dvmn2.inventorycontrolplugin.api.InventoryControlApi;
import net.dvmn2.posteffectcontrolplugin.api.PostEffectApi;
import org.bukkit.plugin.Plugin;

/**
 * Creates the optional integrations. Each factory touches the classes of its partner plugin only after checking
 * that the partner is enabled, so a missing partner never causes a class loading error.
 */
public final class Bridges {

    private static final String POST_EFFECT_PLUGIN = "PostEffectControlPlugin";
    private static final String INVENTORY_PLUGIN = "InventoryControlPlugin";
    private static final String GSIT_PLUGIN = "GSit";

    private Bridges() {
    }

    /** Returns the PostEffectControlPlugin integration, or {@link ScreenEffects#NONE}. */
    public static ScreenEffects screenEffects(Plugin plugin) {
        if (plugin.getServer().getPluginManager().isPluginEnabled(POST_EFFECT_PLUGIN)) {
            PostEffectApi api = plugin.getServer().getServicesManager().load(PostEffectApi.class);
            if (api != null) {
                return new PostEffectBridge(api, plugin.getLogger());
            }
        }
        plugin.getLogger().info("PostEffectControlPlugin not found; screen effects are disabled.");
        return ScreenEffects.NONE;
    }

    /** Returns the InventoryControlPlugin integration, or {@link SlotLocks#NONE}. */
    public static SlotLocks slotLocks(Plugin plugin) {
        if (plugin.getServer().getPluginManager().isPluginEnabled(INVENTORY_PLUGIN)) {
            InventoryControlApi api = plugin.getServer().getServicesManager().load(InventoryControlApi.class);
            if (api != null) {
                return new InventoryBridge(api);
            }
        }
        plugin.getLogger().info("InventoryControlPlugin not found; slot locks are disabled.");
        return SlotLocks.NONE;
    }

    /** Returns true if GSit is enabled. */
    public static boolean isGSitPresent(Plugin plugin) {
        return plugin.getServer().getPluginManager().isPluginEnabled(GSIT_PLUGIN);
    }

    /** Returns the GSit integration, or {@link Poses#NONE}. */
    public static Poses poses(Plugin plugin) {
        if (isGSitPresent(plugin)) {
            return new GSitPoseBridge();
        }
        plugin.getLogger().info("GSit not found; crawling and lying are disabled.");
        return Poses.NONE;
    }
}
