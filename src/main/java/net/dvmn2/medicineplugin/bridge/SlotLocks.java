package net.dvmn2.medicineplugin.bridge;

import org.bukkit.entity.Player;

import java.util.Set;

/**
 * Inventory slot locks of a player, backed by InventoryControlPlugin when it is installed. Main thread only.
 */
public interface SlotLocks {

    /** Used when InventoryControlPlugin is missing; every call is ignored. */
    SlotLocks NONE = new SlotLocks() {
        @Override
        public void set(Player player, Set<Integer> slots, Set<Integer> craftingCells) {
        }

        @Override
        public void clear(Player player) {
        }
    };

    /** Replaces the locks of this plugin; empty sets remove them. */
    void set(Player player, Set<Integer> slots, Set<Integer> craftingCells);

    /** Removes every lock of this plugin. */
    void clear(Player player);
}
