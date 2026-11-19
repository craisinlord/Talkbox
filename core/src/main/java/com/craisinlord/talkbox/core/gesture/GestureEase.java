package com.craisinlord.talkbox.core.gesture;

import java.util.Locale;

enum GestureEase {
    LINEAR,
    STEP,
    SMOOTH,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT;

    private static final String CATMULL_ROM = "CATMULLROM";

    float progress(float linear) {
        return switch (this) {
            case STEP -> 0f;
            case EASE_IN -> linear * linear;
            case EASE_OUT -> linear * (2f - linear);
            case EASE_IN_OUT -> Gesture.ease(linear);
            default -> linear;
        };
    }

    static GestureEase byName(String name) {
        String key = name.trim().toUpperCase(Locale.ROOT);
        if (key.equals(CATMULL_ROM)) {
            return SMOOTH;
        }
        for (GestureEase ease : values()) {
            if (ease.name().equals(key)) {
                return ease;
            }
        }
        return null;
    }

    static GestureEase ofAnimation(String name) {
        GestureEase known = byName(name);
        if (known != null) {
            return known;
        }
        String key = name.trim().toLowerCase(Locale.ROOT);
        if (key.startsWith("easeinout")) {
            return EASE_IN_OUT;
        }
        if (key.startsWith("easein")) {
            return EASE_IN;
        }
        return key.startsWith("easeout") ? EASE_OUT : LINEAR;
    }
}
