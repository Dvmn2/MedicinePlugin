package net.dvmn2.medicineplugin.util;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Minecraft-compatible primitive encoders for the plugin message payloads.
 */
public final class Wire {

    private static final int VARINT_PAYLOAD_BITS = 7;
    private static final int VARINT_PAYLOAD_MASK = 0x7F;
    private static final int VARINT_CONTINUE_BIT = 0x80;

    private Wire() {
    }

    /** Writes a VarInt as in the game protocol. */
    public static void writeVarInt(DataOutputStream out, int value) throws IOException {
        int rest = value;
        while ((rest & ~VARINT_PAYLOAD_MASK) != 0) {
            out.writeByte((rest & VARINT_PAYLOAD_MASK) | VARINT_CONTINUE_BIT);
            rest >>>= VARINT_PAYLOAD_BITS;
        }
        out.writeByte(rest);
    }

    /** Writes a string as a VarInt byte length followed by UTF-8. */
    public static void writeString(DataOutputStream out, String value) throws IOException {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        writeVarInt(out, bytes.length);
        out.write(bytes);
    }
}
