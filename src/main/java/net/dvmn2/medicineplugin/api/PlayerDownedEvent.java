package net.dvmn2.medicineplugin.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 * Fired before a player falls unconscious. Fired on the main thread. When a handler cancels it, the damage that
 * caused it is applied normally (the player may die); other causes are ignored.
 */
public final class PlayerDownedEvent extends Event implements Cancellable {

    /** What brought the player down. */
    public enum Cause {
        /** Damage that would have killed the player. */
        DAMAGE,
        /** Damage over time of a condition, such as bleeding. */
        CONDITION,
        /** The offline progression would have killed the player. */
        OFFLINE,
        /** Requested through {@link MedicineApi} or a command. */
        API
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Cause cause;
    private boolean cancelled;

    public PlayerDownedEvent(Player player, Cause cause) {
        this.player = player;
        this.cause = cause;
    }

    public Player getPlayer() {
        return player;
    }

    public Cause getCause() {
        return cause;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
