package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.sequence.Easing;

final class Tween {
    private double from;
    private double to;
    private long atMs;
    private int durationMs;
    private Easing easing = Easing.LINEAR;

    Tween(double initial) {
        from = initial;
        to = initial;
    }

    void retarget(long startMs, Double explicitFrom, double target, int duration, Easing ease) {
        from = explicitFrom != null ? explicitFrom : valueAt(startMs);
        to = target;
        atMs = startMs;
        durationMs = Math.max(0, duration);
        easing = ease == null ? Easing.LINEAR : ease;
    }

    double valueAt(long timeMs) {
        if (durationMs <= 0 || timeMs >= atMs + durationMs) {
            return timeMs < atMs ? from : to;
        }
        if (timeMs <= atMs) {
            return from;
        }
        return from + (to - from) * easing.apply((timeMs - atMs) / (double) durationMs);
    }
}
