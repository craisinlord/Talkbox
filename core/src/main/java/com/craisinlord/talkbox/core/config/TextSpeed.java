package com.craisinlord.talkbox.core.config;

import java.util.Locale;
import java.util.Optional;

public enum TextSpeed {
    SLOW(20),
    NORMAL(45),
    FAST(90),
    INSTANT(0);

    private final int charsPerSecond;

    TextSpeed(int charsPerSecond) {
        this.charsPerSecond = charsPerSecond;
    }

    public int charsPerSecond() {
        return charsPerSecond;
    }

    public boolean isInstant() {
        return this == INSTANT;
    }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<TextSpeed> byName(String name) {
        for (TextSpeed speed : values()) {
            if (speed.serializedName().equalsIgnoreCase(name)) {
                return Optional.of(speed);
            }
        }
        return Optional.empty();
    }
}
