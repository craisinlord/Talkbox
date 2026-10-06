package com.craisinlord.talkbox.core.client.conversation;

import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;

final class Backlog {
    private final ArrayDeque<BacklogEntry> entries = new ArrayDeque<>();
    private int capacity;
    private List<BacklogEntry> snapshot = List.of();

    Backlog(int capacity) {
        this.capacity = Math.max(0, capacity);
    }

    void add(BacklogEntry entry) {
        Objects.requireNonNull(entry, "entry");
        if (capacity == 0) {
            return;
        }
        entries.addLast(entry);
        trim();
        snapshot = null;
    }

    void resize(int newCapacity) {
        capacity = Math.max(0, newCapacity);
        trim();
        snapshot = null;
    }

    int capacity() {
        return capacity;
    }

    void clear() {
        entries.clear();
        snapshot = List.of();
    }

    List<BacklogEntry> entries() {
        if (snapshot == null) {
            snapshot = List.copyOf(entries);
        }
        return snapshot;
    }

    private void trim() {
        while (entries.size() > capacity) {
            entries.removeFirst();
        }
    }
}
