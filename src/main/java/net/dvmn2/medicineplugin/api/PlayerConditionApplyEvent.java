package net.dvmn2.medicineplugin.api;

import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Fired before a condition is added to a player or its severity is raised. The player may be offline.
 * Fired on the main thread; cancelling it keeps the state unchanged. A listener may change the severity.
 */
public final class PlayerConditionApplyEvent extends Event implements Cancellable {

    /** Why the condition is applied. */
    public enum Cause {
        /** Mapped from damage taken by the player. */
        DAMAGE,
        /** Spawned by another condition, e.g. an infection after an untreated wound. */
        SPAWN,
        /** Requested through {@link MedicineApi}. */
        API,
        /** Requested by an administrator command. */
        COMMAND
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String conditionId;
    private final BodyPart part;
    private final Cause cause;
    private int severity;
    private boolean cancelled;

    public PlayerConditionApplyEvent(UUID playerId, String conditionId, BodyPart part, int severity, Cause cause) {
        this.playerId = playerId;
        this.conditionId = conditionId;
        this.part = part;
        this.severity = severity;
        this.cause = cause;
    }

    public UUID getPlayerId() {
        return playerId;
    }

    public String getConditionId() {
        return conditionId;
    }

    public BodyPart getPart() {
        return part;
    }

    public Cause getCause() {
        return cause;
    }

    /** Returns the severity that will be applied. */
    public int getSeverity() {
        return severity;
    }

    /** Changes the severity; the value is clamped to the range of the condition. */
    public void setSeverity(int severity) {
        this.severity = severity;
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
