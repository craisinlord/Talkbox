package com.craisinlord.talkbox.core.bark;

import java.util.Objects;

public record BarkAudience(Kind kind, double radius) {
    public enum Kind { PLAYER, NEARBY }

    public static final double DEFAULT_NEARBY_RADIUS = 16.0;
    public static final double MAX_RADIUS = 64.0;
    public static final BarkAudience PLAYER = new BarkAudience(Kind.PLAYER, 0);

    public BarkAudience {
        Objects.requireNonNull(kind, "kind");
        if (kind == Kind.PLAYER) {
            radius = 0;
        } else if (!(radius > 0)) {
            radius = DEFAULT_NEARBY_RADIUS;
        } else {
            radius = Math.min(MAX_RADIUS, radius);
        }
    }

    public static BarkAudience nearby(double radius) {
        return new BarkAudience(Kind.NEARBY, radius);
    }
}
