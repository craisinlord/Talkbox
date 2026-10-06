package com.craisinlord.talkbox.core.registry;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class Registry<T> {
    private final String name;
    private final Map<TbId, T> entries = new LinkedHashMap<>();
    private boolean frozen;

    public Registry(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    public synchronized T register(TbId id, T value) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(value, "value");
        if (frozen) {
            throw new IllegalStateException("Registry '" + name + "' is frozen; register " + id + " during mod initialization");
        }
        if (entries.containsKey(id)) {
            throw new IllegalStateException("Duplicate " + name + " registration: " + id);
        }
        entries.put(id, value);
        return value;
    }

    public synchronized Optional<T> get(TbId id) {
        return Optional.ofNullable(entries.get(id));
    }

    public synchronized boolean contains(TbId id) {
        return entries.containsKey(id);
    }

    public synchronized Set<TbId> ids() {
        return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(entries.keySet()));
    }

    public synchronized Map<TbId, T> entries() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(entries));
    }

    public synchronized void freeze() {
        frozen = true;
    }

    public synchronized boolean isFrozen() {
        return frozen;
    }

    private synchronized Snapshot<T> snapshot() {
        return new Snapshot<>(this, new LinkedHashMap<>(entries), frozen);
    }

    private synchronized void restore(Snapshot<T> snapshot) {
        entries.clear();
        entries.putAll(snapshot.entries);
        frozen = snapshot.frozen;
    }

    public static final class Snapshot<T> {
        private final Registry<T> registry;
        private final Map<TbId, T> entries;
        private final boolean frozen;

        private Snapshot(Registry<T> registry, Map<TbId, T> entries, boolean frozen) {
            this.registry = registry;
            this.entries = entries;
            this.frozen = frozen;
        }

        public void restore() {
            registry.restore(this);
        }
    }

    public static final class TestAccess {
        private TestAccess() {}

        public static <T> Snapshot<T> snapshot(Registry<T> registry) {
            return registry.snapshot();
        }

        public static <T> void restore(Snapshot<T> snapshot) {
            snapshot.restore();
        }
    }
}
