package net.dvmn2.medicineplugin.api;

/**
 * A meter of the player, from 0 (empty) to {@link #MAX} (full).
 */
public enum Need {

    SATIETY,
    HYDRATION,
    ENERGY;

    /** Upper bound of every meter. */
    public static final double MAX = 100.0;
}
