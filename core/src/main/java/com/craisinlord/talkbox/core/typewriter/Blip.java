package com.craisinlord.talkbox.core.typewriter;

import java.util.Objects;

public record Blip(int timeMs, int charIndex, String sound, int sampleIndex, float pitch, float volume, boolean ending) {
    public Blip {
        Objects.requireNonNull(sound, "sound");
        if (timeMs < 0 || charIndex < 0) {
            throw new IllegalArgumentException("Blip time and index cannot be negative");
        }
    }
}
