package net.dvmn2.medicineplugin.api;

/**
 * Outcome of {@link MedicineApi#down}.
 */
public enum DownResult {

    /** The player is now unconscious. */
    SUCCESS,

    /** The player is already unconscious. */
    ALREADY_DOWN,

    /** The player has {@code medicine.bypass}. */
    IMMUNE,

    /** A {@link PlayerDownedEvent} listener vetoed the change. */
    CANCELLED
}
