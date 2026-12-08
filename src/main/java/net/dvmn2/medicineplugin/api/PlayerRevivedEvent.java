package net.dvmn2.medicineplugin.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.Nullable;

/**
 * Fired after an unconscious player has been brought back. Fired on the main thread; it only informs.
 */
public final class PlayerRevivedEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final @Nullable Player reviver;

    public PlayerRevivedEvent(Player player, @Nullable Player reviver) {
        this.player = player;
        this.reviver = reviver;
    }

    public Player getPlayer() {
        return player;
    }

    /** Returns the player who revived, or {@code null} if it was done by the API or a command. */
    public @Nullable Player getReviver() {
        return reviver;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
