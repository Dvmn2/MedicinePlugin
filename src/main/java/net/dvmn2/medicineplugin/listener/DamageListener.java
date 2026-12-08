package net.dvmn2.medicineplugin.listener;

import net.dvmn2.medicineplugin.InjuryMapper;
import net.dvmn2.medicineplugin.MedicineManager;
import net.dvmn2.medicineplugin.api.DownResult;
import net.dvmn2.medicineplugin.api.PlayerDownedEvent;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.EnumSet;
import java.util.Set;

/**
 * Maps damage to injuries and turns lethal damage into the unconscious state.
 */
public final class DamageListener implements Listener {

    /** Causes that always kill: the void, commands and the world border must not be survivable. */
    private static final Set<DamageCause> FINAL_CAUSES =
            EnumSet.of(DamageCause.VOID, DamageCause.KILL, DamageCause.SUICIDE, DamageCause.WORLD_BORDER);

    private final MedicineManager manager;
    private final InjuryMapper injuries;

    public DamageListener(MedicineManager manager, InjuryMapper injuries) {
        this.manager = manager;
        this.injuries = injuries;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || !manager.isTracked(player)) {
            return;
        }
        DamageCause cause = event.getCause();
        double damage = event.getFinalDamage();
        if (manager.isUnconscious(player.getUniqueId())) {
            if (!FINAL_CAUSES.contains(cause)) {
                event.setCancelled(true);
                manager.penalize(player, damage);
            }
            return;
        }
        if (damage > 0) {
            Entity source = event instanceof EntityDamageByEntityEvent byEntity ? byEntity.getDamager() : null;
            injuries.onDamage(player, cause, source, damage);
        }
        boolean lethal = player.getHealth() - damage <= 0;
        if (lethal && !FINAL_CAUSES.contains(cause) && manager.canFallUnconscious(player)
                && manager.down(player, PlayerDownedEvent.Cause.DAMAGE) == DownResult.SUCCESS) {
            event.setCancelled(true);
        }
    }
}
