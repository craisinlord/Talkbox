package com.craisinlord.talkbox.core.sequence.timeline;

public record TimePoint(int anchor, double offset) {
    public static final int START = -1;

    public TimePoint {
        if (anchor < START) {
            throw new IllegalArgumentException("anchor " + anchor);
        }
        offset = Math.max(0, offset);
    }

    public static TimePoint start(double offset) {
        return new TimePoint(START, offset);
    }

    public boolean fromStart() {
        return anchor == START;
    }

    public TimePoint plus(double seconds) {
        return new TimePoint(anchor, offset + seconds);
    }
}
