package net.dvmn2.medicineplugin.model;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.Need;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mutable medical state of one player: meters, conditions and the unconscious flag. Main thread only.
 */
public final class PlayerHealth {

    private final Map<Need, Double> needs = new EnumMap<>(Need.class);
    private final List<Condition> conditions = new ArrayList<>();
    private final Set<String> appliedEffects = new LinkedHashSet<>();
    private boolean unconscious;
    private double bleedoutSeconds;
    private long lastSeenMillis;

    /** Creates a state with every meter at the given value. */
    public PlayerHealth(double initialNeed, long nowMillis) {
        for (Need need : Need.values()) {
            needs.put(need, initialNeed);
        }
        lastSeenMillis = nowMillis;
    }

    public double getNeed(Need need) {
        return needs.get(need);
    }

    /** Sets a meter, clamped to 0..{@link Need#MAX}. */
    public void setNeed(Need need, double value) {
        needs.put(need, Math.max(0.0, Math.min(Need.MAX, value)));
    }

    /** Returns the live list of conditions. */
    public List<Condition> conditions() {
        return conditions;
    }

    /** Returns the condition with this id and part, or {@code null}. */
    public @Nullable Condition find(String id, BodyPart part) {
        for (Condition condition : conditions) {
            if (condition.matches(id, part)) {
                return condition;
            }
        }
        return null;
    }

    /** Returns the names of the screen effects granted by this plugin; persisted to clean up after a crash. */
    public Set<String> appliedEffects() {
        return appliedEffects;
    }

    public boolean isUnconscious() {
        return unconscious;
    }

    /** Returns the time left before an unconscious player dies, seconds. */
    public double getBleedoutSeconds() {
        return bleedoutSeconds;
    }

    /** Puts the player into the unconscious state with the given bleed-out time. */
    public void setUnconscious(double bleedoutSeconds) {
        unconscious = true;
        this.bleedoutSeconds = bleedoutSeconds;
    }

    /** Changes the remaining bleed-out time of an unconscious player. */
    public void setBleedoutSeconds(double seconds) {
        bleedoutSeconds = seconds;
    }

    /** Clears the unconscious flag. */
    public void setConscious() {
        unconscious = false;
        bleedoutSeconds = 0;
    }

    /** Returns the wall clock time of the last update, epoch milliseconds. */
    public long getLastSeenMillis() {
        return lastSeenMillis;
    }

    public void setLastSeenMillis(long millis) {
        lastSeenMillis = millis;
    }
}
