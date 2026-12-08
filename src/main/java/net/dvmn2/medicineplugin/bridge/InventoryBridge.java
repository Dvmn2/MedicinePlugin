package net.dvmn2.medicineplugin.bridge;

import net.dvmn2.inventorycontrolplugin.api.InventoryControlApi;
import net.dvmn2.inventorycontrolplugin.api.SlotRestrictions;
import org.bukkit.entity.Player;

import java.util.Set;

/**
 * {@link SlotLocks} over the InventoryControlPlugin layer API (version 2.2.0 or newer). Created only when that
 * plugin is enabled.
 */
public final class InventoryBridge implements SlotLocks {

    /** Layer source id of this plugin. */
    private static final String SOURCE = "medicine";

    private final InventoryControlApi api;

    public InventoryBridge(InventoryControlApi api) {
        this.api = api;
    }

    @Override
    public void set(Player player, Set<Integer> slots, Set<Integer> craftingCells) {
        api.setLayer(player.getUniqueId(), SOURCE, new SlotRestrictions(slots, craftingCells));
    }

    @Override
    public void clear(Player player) {
        api.clearLayer(player.getUniqueId(), SOURCE);
    }
}
