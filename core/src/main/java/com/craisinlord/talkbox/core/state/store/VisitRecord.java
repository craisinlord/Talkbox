package com.craisinlord.talkbox.core.state.store;

public record VisitRecord(int count, long lastTime) {
    public VisitRecord {
        if (count < 0) {
            throw new IllegalArgumentException("count must not be negative but was " + count);
        }
    }

    public VisitRecord next(long time) {
        return new VisitRecord(count == Integer.MAX_VALUE ? count : count + 1, time);
    }
}
