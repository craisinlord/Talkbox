package com.craisinlord.talkbox.core.debug;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class TraceRecorder implements TraceSink {
    public static final int DEFAULT_CAPACITY = 512;

    private final int capacity;
    private final ArrayDeque<TraceEvent> events = new ArrayDeque<>();

    public TraceRecorder() {
        this(DEFAULT_CAPACITY);
    }

    public TraceRecorder(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1");
        }
        this.capacity = capacity;
    }

    @Override
    public synchronized void record(TraceEvent event) {
        Objects.requireNonNull(event, "event");
        if (events.size() == capacity) {
            events.pollFirst();
        }
        events.addLast(event);
    }

    public synchronized List<TraceEvent> events() {
        return List.copyOf(events);
    }

    public synchronized List<TraceEvent> events(UUID session) {
        List<TraceEvent> result = new ArrayList<>();
        for (TraceEvent event : events) {
            if (event.session().equals(session)) {
                result.add(event);
            }
        }
        return List.copyOf(result);
    }

    public synchronized <T extends TraceEvent> List<T> events(Class<T> type) {
        List<T> result = new ArrayList<>();
        for (TraceEvent event : events) {
            if (type.isInstance(event)) {
                result.add(type.cast(event));
            }
        }
        return List.copyOf(result);
    }

    public synchronized int size() {
        return events.size();
    }

    public synchronized void clear() {
        events.clear();
    }
}
