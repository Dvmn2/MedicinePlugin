package net.dvmn2.medicineplugin.listener;

import dev.geco.gsit.api.event.PrePlayerStopCrawlEvent;
import dev.geco.gsit.api.event.PrePlayerStopPoseEvent;
import net.dvmn2.medicineplugin.EffectSync;
import net.dvmn2.medicineplugin.model.PoseKind;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

/**
 * Keeps GSit from standing up a player whom the plugin holds in a pose. Registered only when GSit is installed.
 */
public final class GSitListener implements Listener {

    private final EffectSync effects;

    public GSitListener(EffectSync effects) {
        this.effects = effects;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStopPose(PrePlayerStopPoseEvent event) {
        boolean holdsLying = effects.requiredPose(event.getPlayer().getUniqueId()) == PoseKind.LIE;
        if (event.getReason().isCancellable() && holdsLying) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onStopCrawl(PrePlayerStopCrawlEvent event) {
        boolean holdsCrawl = effects.requiredPose(event.getPlayer().getUniqueId()) == PoseKind.CRAWL;
        if (event.getReason().isCancellable() && holdsCrawl) {
            event.setCancelled(true);
        }
    }
}
