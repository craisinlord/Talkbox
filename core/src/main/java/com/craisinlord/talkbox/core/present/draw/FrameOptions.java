package com.craisinlord.talkbox.core.present.draw;

import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import java.util.Objects;

public record FrameOptions(AccessibilitySettings accessibility, long seed, int fadeInMs, float opacity) {
    public static final FrameOptions DEFAULT = new FrameOptions(AccessibilitySettings.DEFAULT, 0L, 0, 1f);

    public FrameOptions {
        Objects.requireNonNull(accessibility, "accessibility");
        fadeInMs = Math.max(0, fadeInMs);
        opacity = Float.isNaN(opacity) ? 1f : Math.max(0f, Math.min(1f, opacity));
    }

    public FrameOptions withAccessibility(AccessibilitySettings value) {
        return new FrameOptions(value, seed, fadeInMs, opacity);
    }

    public FrameOptions withSeed(long value) {
        return new FrameOptions(accessibility, value, fadeInMs, opacity);
    }

    public FrameOptions withFadeInMs(int value) {
        return new FrameOptions(accessibility, seed, value, opacity);
    }

    public FrameOptions withOpacity(float value) {
        return new FrameOptions(accessibility, seed, fadeInMs, value);
    }
}
