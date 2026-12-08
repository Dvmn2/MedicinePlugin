package net.dvmn2.medicineplugin.bridge;

import net.dvmn2.medicineplugin.model.PoseKind;
import org.bukkit.entity.Player;

/**
 * Crawling and lying poses of a player, backed by GSit when it is installed. Main thread only.
 */
public interface Poses {

    /** Used when GSit is missing; every call is ignored. */
    Poses NONE = (player, kind) -> {
    };

    /** Brings the player into the pose; the call is idempotent. {@link PoseKind#NONE} stands the player up. */
    void hold(Player player, PoseKind kind);
}
