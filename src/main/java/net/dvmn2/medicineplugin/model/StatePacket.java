package net.dvmn2.medicineplugin.model;

import net.dvmn2.medicineplugin.util.Wire;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * S2C {@code dvmn2:med_state}: the full visual state of a player for the Medicine mod. A new packet replaces the
 * previous state entirely.
 * <pre>
 * VarInt  protocol            (PROTOCOL)
 * VarInt  satiety             0..100
 * VarInt  hydration           0..100
 * VarInt  energy              0..100
 * VarInt  downedSeconds       0 when conscious, otherwise the bleed-out time left, seconds, at least 1
 * VarInt  downedTotalSeconds  full bleed-out time, seconds; 0 when conscious
 * VarInt  count               number of conditions, 0..MAX_CONDITIONS
 * count times:
 *   String  id                condition id, max 32 bytes
 *   VarInt  part              ordinal of BodyPart: 0 head, 1 torso, 2 left arm, 3 right arm, 4 left leg,
 *                             5 right leg, 6 whole body
 *   VarInt  severity          1 or more
 *   VarInt  rgb               0xRRGGBB color for the HUD
 * </pre>
 *
 * @param satiety      satiety meter, 0..100
 * @param hydration    hydration meter, 0..100
 * @param energy       energy meter, 0..100
 * @param downedSeconds bleed-out time left, 0 when conscious
 * @param downedTotalSeconds full bleed-out time, 0 when conscious
 * @param conditions   conditions to show, already limited to {@link #MAX_CONDITIONS}
 */
public record StatePacket(int satiety, int hydration, int energy, int downedSeconds, int downedTotalSeconds,
                          List<Entry> conditions) {

    /** Plugin message channel. */
    public static final String CHANNEL = "dvmn2:med_state";

    /** Protocol version; bumped on every format change. */
    public static final int PROTOCOL = 1;

    /** Most conditions sent in one packet. */
    public static final int MAX_CONDITIONS = 32;

    /**
     * One condition on the wire.
     *
     * @param id       condition id
     * @param partOrdinal ordinal of the body part
     * @param severity severity, 1 or more
     * @param rgb      HUD color, 0xRRGGBB
     */
    public record Entry(String id, int partOrdinal, int severity, int rgb) {
    }

    public StatePacket {
        conditions = List.copyOf(conditions);
    }

    /** Encodes the packet. */
    public byte[] encode() {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            Wire.writeVarInt(out, PROTOCOL);
            Wire.writeVarInt(out, satiety);
            Wire.writeVarInt(out, hydration);
            Wire.writeVarInt(out, energy);
            Wire.writeVarInt(out, downedSeconds);
            Wire.writeVarInt(out, downedTotalSeconds);
            Wire.writeVarInt(out, conditions.size());
            for (Entry entry : conditions) {
                Wire.writeString(out, entry.id());
                Wire.writeVarInt(out, entry.partOrdinal());
                Wire.writeVarInt(out, entry.severity());
                Wire.writeVarInt(out, entry.rgb());
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Writing to memory cannot fail", ex);
        }
        return bytes.toByteArray();
    }
}
