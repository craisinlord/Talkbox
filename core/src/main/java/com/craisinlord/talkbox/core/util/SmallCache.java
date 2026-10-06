package com.craisinlord.talkbox.core.util;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class SmallCache<K, V> {
    private final Map<K, V> values = new ConcurrentHashMap<>();
    private final int limit;
    private final Function<? super K, ? extends V> compute;

    public SmallCache(int limit, Function<? super K, ? extends V> compute) {
        this.limit = Math.max(1, limit);
        this.compute = Objects.requireNonNull(compute, "compute");
    }

    public V get(K key) {
        V value = values.get(key);
        if (value != null) {
            return value;
        }
        if (values.size() >= limit) {
            values.clear();
        }
        V made = compute.apply(key);
        values.put(key, made);
        return made;
    }

    public int size() {
        return values.size();
    }
}
