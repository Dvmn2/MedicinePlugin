package net.dvmn2.medicineplugin.listener;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.FoodProperties;
import net.dvmn2.medicineplugin.MedicineManager;
import net.dvmn2.medicineplugin.MedicineSettings;
import net.dvmn2.medicineplugin.api.Need;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerBedLeaveEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.ItemStack;

import java.util.function.Supplier;

/**
 * Feeds the need meters: eating, drinking and sleeping; and hides the vanilla hunger mechanics.
 */
public final class NeedsListener implements Listener {

    private final MedicineManager manager;
    private final Supplier<MedicineSettings> settings;

    public NeedsListener(MedicineManager manager, Supplier<MedicineSettings> settings) {
        this.manager = manager;
        this.settings = settings;
    }

    /** Vanilla hunger changes are ignored: the food bar only mirrors the satiety meter. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFoodLevelChange(FoodLevelChangeEvent event) {
        if (settings.get().replaceVanillaHunger() && event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onConsume(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        if (!manager.isTracked(player)) {
            return;
        }
        MedicineSettings.Needs needs = settings.get().needs();
        ItemStack item = event.getItem();
        FoodProperties food = item.getData(DataComponentTypes.FOOD);
        if (food != null) {
            manager.addNeed(player.getUniqueId(), Need.SATIETY, food.nutrition() * needs.nutritionToSatiety());
        }
        Double hydration = needs.drinks().get(item.getType());
        if (hydration != null) {
            manager.addNeed(player.getUniqueId(), Need.HYDRATION, hydration);
        }
    }

    /** Waking up in daylight means the night was slept through, which restores energy. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBedLeave(PlayerBedLeaveEvent event) {
        Player player = event.getPlayer();
        if (manager.isTracked(player) && player.getWorld().isDayTime()) {
            manager.addNeed(player.getUniqueId(), Need.ENERGY, settings.get().needs().sleepEnergyRestore());
        }
    }
}
