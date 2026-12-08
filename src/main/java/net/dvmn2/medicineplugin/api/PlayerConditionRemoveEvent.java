package net.dvmn2.medicineplugin.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

import java.util.UUID;

/**
 * Fired after a condition has been removed from a player. The player may be offline. Fired on the main thread;
 * it only informs and cannot be cancelled.
 */
public final class PlayerConditionRemoveEvent extends Event {

    /** Why the condition is gone. */
    public enum Cause {
        /** The condition healed on its own. */
        NATURAL,
        /** A treatment cured it. */
        TREATMENT,
        /** Removed through {@link MedicineApi}. */
        API,
        /** Removed by an administrator command. */
        COMMAND,
        /** The player died. */
        DEATH
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final UUID playerId;
    private final String conditionId;
    private final BodyPart part;
    private final Cause cause;

    public PlayerConditionRemoveEvent(UUID playerId, String conditionId, BodyPart part, Cause cause) {
        this.playerId = playerId;
        this.conditionId = conditionId;
        this.part = part;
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

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
