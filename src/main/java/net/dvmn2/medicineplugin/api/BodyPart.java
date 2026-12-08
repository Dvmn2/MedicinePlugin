package net.dvmn2.medicineplugin.api;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Part of the body a condition is attached to. {@link #BODY} is for systemic conditions (poisoning, hunger).
 */
public enum BodyPart {

    HEAD,
    TORSO,
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_LEG,
    RIGHT_LEG,
    BODY;

    /**
     * Parses a part name, ignoring case and treating {@code -} as {@code _}.
     *
     * @param name the name, may be {@code null}
     * @return the part, or {@code null} if the name is unknown
     */
    public static @Nullable BodyPart parse(@Nullable String name) {
        if (name == null) {
            return null;
        }
        String normalized = name.trim().toUpperCase(Locale.ROOT).replace('-', '_');
        for (BodyPart part : values()) {
            if (part.name().equals(normalized)) {
                return part;
            }
        }
        return null;
    }
}
