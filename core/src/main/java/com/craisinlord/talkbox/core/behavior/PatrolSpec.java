package com.craisinlord.talkbox.core.behavior;

import java.util.List;
import java.util.Locale;

public record PatrolSpec(List<PlaceRef> points, Mode mode, int pauseMinTicks, int pauseMaxTicks, double speed) {
    public static final double DEFAULT_SPEED = 0.6;

    public enum Mode {
        LOOP,
        PING_PONG;

        public String serializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Mode byName(String name) {
            for (Mode mode : values()) {
                if (mode.serializedName().equals(name)) {
                    return mode;
                }
            }
            return null;
        }
    }

    public PatrolSpec {
        points = points == null ? List.of() : List.copyOf(points);
        mode = mode == null ? Mode.LOOP : mode;
        pauseMinTicks = Math.max(0, pauseMinTicks);
        pauseMaxTicks = Math.max(pauseMinTicks, pauseMaxTicks);
        speed = speed <= 0 ? DEFAULT_SPEED : speed;
    }
}
