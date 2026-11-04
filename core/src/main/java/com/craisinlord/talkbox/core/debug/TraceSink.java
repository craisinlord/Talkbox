package com.craisinlord.talkbox.core.debug;

import java.util.Objects;

@FunctionalInterface
public interface TraceSink {
    TraceSink NONE = event -> {};

    void record(TraceEvent event);

    default TraceSink and(TraceSink other) {
        Objects.requireNonNull(other, "other");
        if (other == NONE) {
            return this;
        }
        if (this == NONE) {
            return other;
        }
        return event -> {
            record(event);
            other.record(event);
        };
    }
}
