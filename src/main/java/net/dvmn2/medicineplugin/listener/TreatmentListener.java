package net.dvmn2.medicineplugin.listener;

import net.dvmn2.medicineplugin.Lang;
import net.dvmn2.medicineplugin.MedicineManager;
import net.dvmn2.medicineplugin.TreatmentItemFactory;
import net.dvmn2.medicineplugin.TreatmentManager;
import net.dvmn2.medicineplugin.config.TreatmentDef;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/**
 * Starts the use of treatment items: right click in the air for yourself, right click on a player for others,
 * and an empty hand on an unconscious player for resuscitation.
 */
public final class TreatmentListener implements Listener {

    private final TreatmentManager treatments;
    private final TreatmentItemFactory items;
    private final MedicineManager manager;

    public TreatmentListener(TreatmentManager treatments, TreatmentItemFactory items, MedicineManager manager) {
        this.treatments = treatments;
        this.items = items;
        this.manager = manager;
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || !isRightClick(event.getAction())) {
            return;
        }
        Player player = event.getPlayer();
        TreatmentDef def = items.identify(player.getInventory().getItemInMainHand());
        if (def == null) {
            return;
        }
        // The item has no vanilla use; cancelling stops placing and bottle filling.
        event.setUseItemInHand(Event.Result.DENY);
        event.setUseInteractedBlock(Event.Result.DENY);
        report(player, treatments.start(player, player, def));
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event instanceof PlayerInteractAtEntityEvent
                || !(event.getRightClicked() instanceof Player target)) {
            return;
        }
        Player player = event.getPlayer();
        TreatmentDef def = items.identify(player.getInventory().getItemInMainHand());
        boolean empty = player.getInventory().getItemInMainHand().getType().isAir();
        if (def == null && !(empty && manager.isUnconscious(target.getUniqueId()))) {
            return;
        }
        event.setCancelled(true);
        report(player, treatments.start(player, target, def));
    }

    private void report(Player player, TreatmentManager.UseResult result) {
        Lang.Key key = switch (result) {
            case STARTED -> Lang.Key.TREAT_START;
            case NO_PERMISSION -> Lang.Key.NO_PERMISSION;
            case NO_SELF -> Lang.Key.TREAT_NO_SELF;
            case NO_OTHERS -> Lang.Key.TREAT_NO_OTHERS;
            case NOTHING_TO_TREAT -> Lang.Key.TREAT_NOTHING;
            case BUSY -> Lang.Key.TREAT_BUSY;
            case DONE -> null;
        };
        if (key != null) {
            player.sendActionBar(Lang.get(key, player));
        }
    }

    private static boolean isRightClick(Action action) {
        return action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK;
    }
}
