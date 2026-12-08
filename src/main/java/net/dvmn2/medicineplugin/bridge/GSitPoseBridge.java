package net.dvmn2.medicineplugin.bridge;

import dev.geco.gsit.api.GSitAPI;
import dev.geco.gsit.model.Crawl;
import dev.geco.gsit.model.CrawlType;
import dev.geco.gsit.model.Pose;
import dev.geco.gsit.model.PoseType;
import dev.geco.gsit.model.StopReason;
import net.dvmn2.medicineplugin.model.PoseKind;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * {@link Poses} over the GSit API. Created only when GSit is enabled, so its classes are never loaded otherwise.
 * Only poses started by this bridge are ever stopped, so a player's own {@code /sit} or {@code /crawl} survives.
 */
public final class GSitPoseBridge implements Poses {

    private final Set<UUID> held = new HashSet<>();

    @Override
    public void hold(Player player, PoseKind kind) {
        UUID id = player.getUniqueId();
        switch (kind) {
            case NONE -> {
                if (held.remove(id)) {
                    stopCrawl(player);
                    stopPose(player);
                }
            }
            case CRAWL -> {
                if (held.contains(id)) {
                    stopPose(player);
                }
                if (GSitAPI.getCrawlByPlayer(player) == null && GSitAPI.startCrawl(player, CrawlType.COMMAND) != null) {
                    held.add(id);
                }
            }
            case LIE -> {
                if (held.contains(id)) {
                    stopCrawl(player);
                }
                if (GSitAPI.getPoseByPlayer(player) == null
                        && GSitAPI.createPose(player.getLocation().getBlock(), player, PoseType.LAY) != null) {
                    held.add(id);
                }
            }
        }
    }

    private static void stopCrawl(Player player) {
        Crawl crawl = GSitAPI.getCrawlByPlayer(player);
        if (crawl != null) {
            GSitAPI.stopCrawl(crawl, StopReason.PLUGIN);
        }
    }

    private static void stopPose(Player player) {
        Pose pose = GSitAPI.getPoseByPlayer(player);
        if (pose != null) {
            GSitAPI.removePose(pose, StopReason.PLUGIN);
        }
    }
}
