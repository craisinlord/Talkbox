package com.craisinlord.talkbox.core.client.camera;

import java.util.Locale;
import java.util.Optional;

public enum CameraSide {
    RIGHT,
    LEFT;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<CameraSide> byKey(String key) {
        if (key != null) {
            for (CameraSide side : values()) {
                if (side.key().equals(key.trim().toLowerCase(Locale.ROOT))) {
                    return Optional.of(side);
                }
            }
        }
        return Optional.empty();
    }
}
