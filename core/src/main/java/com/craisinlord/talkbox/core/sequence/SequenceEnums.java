package com.craisinlord.talkbox.core.sequence;

import java.util.Locale;
import java.util.Optional;

public final class SequenceEnums {
    private SequenceEnums() {}

    public enum CameraPath { SPLINE, LINEAR }

    public enum LineDisplay { SUBTITLE, BOX }

    public enum MusicMode { PLAY, STOP, FADE }

    public enum SkipRule { ALWAYS, NEVER, AFTER_SEEN }

    public enum Side { CLIENT, SERVER, CONTROL }

    public static String key(Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    public static <E extends Enum<E>> Optional<E> byKey(Class<E> type, String key) {
        if (key == null) {
            return Optional.empty();
        }
        String wanted = key.trim().toUpperCase(Locale.ROOT);
        for (E value : type.getEnumConstants()) {
            if (value.name().equals(wanted)) {
                return Optional.of(value);
            }
        }
        return Optional.empty();
    }
}
