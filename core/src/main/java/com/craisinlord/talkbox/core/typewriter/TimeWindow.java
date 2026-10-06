package com.craisinlord.talkbox.core.typewriter;

public record TimeWindow(int startMs, int endMs) {
    public TimeWindow {
        if (startMs < 0 || endMs < startMs) {
            throw new IllegalArgumentException("Invalid time window " + startMs + ".." + endMs);
        }
    }

    public boolean contains(int timeMs) {
        return timeMs >= startMs && timeMs < endMs;
    }
}
