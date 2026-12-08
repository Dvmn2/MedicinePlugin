package net.dvmn2.medicineplugin.api;

/**
 * Outcome of {@link MedicineApi#applyCondition}.
 */
public enum ConditionResult {

    /** The condition was added or its severity was raised. */
    SUCCESS,

    /** The player already has the condition with the same or a higher severity. */
    UNCHANGED,

    /** No condition with this id is defined in {@code config.yml}. */
    UNKNOWN_CONDITION,

    /** The condition cannot be attached to this body part. */
    INVALID_PART,

    /** The condition is driven by a need meter and cannot be applied directly. */
    METER_DRIVEN,

    /** The player has {@code medicine.bypass}. */
    IMMUNE,

    /** A {@link PlayerConditionApplyEvent} listener vetoed the change. */
    CANCELLED
}
