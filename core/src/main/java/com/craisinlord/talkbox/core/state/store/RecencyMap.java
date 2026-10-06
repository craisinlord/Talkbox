package com.craisinlord.talkbox.core.state.store;

import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class RecencyMap<V> {
    private final LinkedHashMap<String, V> entries = new LinkedHashMap<>();
    private final Map<String, V> view = Collections.unmodifiableMap(entries);
    private final int capacity;

    public RecencyMap(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1 but was " + capacity);
        }
        this.capacity = capacity;
    }

    public Optional<V> get(String key) {
        return Optional.ofNullable(entries.get(key));
    }

    public void touch(String key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        entries.remove(key);
        entries.put(key, value);
        trim();
    }

    public boolean remove(String key) {
        return entries.remove(key) != null;
    }

    public boolean removeIf(Predicate<String> keyFilter) {
        return entries.keySet().removeIf(keyFilter);
    }

    public void clear() {
        entries.clear();
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public int capacity() {
        return capacity;
    }

    public Map<String, V> view() {
        return view;
    }

    private void trim() {
        Iterator<String> oldest = entries.keySet().iterator();
        while (entries.size() > capacity && oldest.hasNext()) {
            oldest.next();
            oldest.remove();
        }
    }
}
