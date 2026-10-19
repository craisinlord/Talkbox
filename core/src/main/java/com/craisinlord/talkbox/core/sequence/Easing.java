package com.craisinlord.talkbox.core.sequence;

import java.util.Locale;
import java.util.Optional;

public enum Easing {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT,
    SMOOTH;

    public double apply(double t) {
        double u = t <= 0 ? 0 : t >= 1 ? 1 : t;
        switch (this) {
            case EASE_IN:
                return u * u * u;
            case EASE_OUT: {
                double v = 1 - u;
                return 1 - v * v * v;
            }
            case EASE_IN_OUT:
                if (u < 0.5) {
                    return 4 * u * u * u;
                } else {
                    double v = -2 * u + 2;
                    return 1 - v * v * v / 2;
                }
            case SMOOTH:
                return u * u * u * (u * (u * 6 - 15) + 10);
            default:
                return u;
        }
    }

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }

    public static Optional<Easing> byKey(String key) {
        if (key == null) {
            return Optional.empty();
        }
        for (Easing easing : values()) {
            if (easing.key().equals(key.trim().toLowerCase(Locale.ROOT))) {
                return Optional.of(easing);
            }
        }
        return Optional.empty();
    }
}
