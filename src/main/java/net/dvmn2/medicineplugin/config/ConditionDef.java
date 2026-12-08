package net.dvmn2.medicineplugin.config;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.Need;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;

/**
 * Definition of a condition type from {@code config.yml}.
 *
 * @param id             unique id, {@code [a-z0-9_]{1,32}}
 * @param parts          body parts the condition may be attached to
 * @param rgb            color shown by the client mod, 0xRRGGBB
 * @param meter          the need meter that drives the condition, or {@code null} for a regular condition
 * @param meterAbove     true if the condition appears when the meter is high, false when it is low
 * @param meterThresholds meter values at which severity 1, 2, ... starts (descending for low, ascending for high)
 * @param spawns         rules that spawn other conditions
 * @param stages         stage of severity {@code i + 1} at index {@code i}; never empty
 */
public record ConditionDef(String id, Set<BodyPart> parts, int rgb, @Nullable Need meter, boolean meterAbove,
                           List<Double> meterThresholds, List<SpawnRule> spawns, List<Stage> stages) {

    public ConditionDef {
        parts = Set.copyOf(parts);
        meterThresholds = List.copyOf(meterThresholds);
        spawns = List.copyOf(spawns);
        stages = List.copyOf(stages);
    }

    /** Returns the highest severity. */
    public int maxSeverity() {
        return stages.size();
    }

    /** Returns the stage of a severity, clamped to the valid range. */
    public Stage stage(int severity) {
        return stages.get(Math.max(1, Math.min(severity, stages.size())) - 1);
    }

    /** Returns true if the condition is derived from a need meter. */
    public boolean isMeterDriven() {
        return meter != null;
    }

    /**
     * Returns the severity this condition has for a meter value.
     *
     * @param value meter value, 0..100
     * @return 0 when the condition is inactive, otherwise 1..{@link #maxSeverity()}
     */
    public int meterSeverity(double value) {
        int severity = 0;
        for (double threshold : meterThresholds) {
            boolean reached = meterAbove ? value >= threshold : value <= threshold;
            if (!reached) {
                break;
            }
            severity++;
        }
        return Math.min(severity, maxSeverity());
    }
}
