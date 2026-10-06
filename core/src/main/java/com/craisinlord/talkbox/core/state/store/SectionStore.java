package com.craisinlord.talkbox.core.state.store;

import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.UnaryOperator;

public final class SectionStore {
    public enum Event { SET_ASIDE, KEPT_ASIDE, RESTORED }

    @FunctionalInterface
    public interface EventSink {
        void accept(String key, Event event, RuntimeException error);
    }

    private static final String ASIDE_SEPARATOR = "~";

    private final Runnable onChange;
    private EventSink events = (key, event, error) -> {};
    private final Map<String, JsonObject> raw = new LinkedHashMap<>();
    private final Map<String, Object> live = new LinkedHashMap<>();
    private final Map<String, StateSection<?>> codecs = new HashMap<>();
    private final Map<String, JsonObject> quarantined = new LinkedHashMap<>();

    public SectionStore(Runnable onChange) {
        this.onChange = Objects.requireNonNull(onChange, "onChange");
    }

    public void onEvent(EventSink sink) {
        events = Objects.requireNonNull(sink, "sink");
    }

    @SuppressWarnings("unchecked")
    public <T> T get(StateSection<T> section) {
        String key = section.key();
        StateSection<?> bound = codecs.get(key);
        if (bound != null) {
            if (bound != section) {
                throw new IllegalStateException("Section '" + key + "' is already bound to a different codec");
            }
            return (T) live.get(key);
        }
        T value = decodeOrDefault(section);
        raw.remove(key);
        live.put(key, value);
        codecs.put(key, section);
        return value;
    }

    public <T> void put(StateSection<T> section, T value) {
        Objects.requireNonNull(value, "value");
        String key = section.key();
        StateSection<?> bound = codecs.get(key);
        if (bound != null && bound != section) {
            throw new IllegalStateException("Section '" + key + "' is already bound to a different codec");
        }
        raw.remove(key);
        live.put(key, value);
        codecs.put(key, section);
        onChange.run();
    }

    public <T> T update(StateSection<T> section, UnaryOperator<T> change) {
        T next = change.apply(get(section));
        put(section, next);
        return next;
    }

    public boolean contains(String key) {
        return raw.containsKey(key) || live.containsKey(key);
    }

    public Set<String> keys() {
        Set<String> keys = new LinkedHashSet<>(raw.keySet());
        keys.addAll(live.keySet());
        return Collections.unmodifiableSet(keys);
    }

    public Set<String> quarantinedKeys() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(quarantined.keySet()));
    }

    public boolean reset(String key) {
        boolean removed = raw.remove(key) != null;
        removed |= live.remove(key) != null;
        removed |= quarantined.keySet().removeIf(slot -> slot.equals(key) || slot.startsWith(key + ASIDE_SEPARATOR));
        codecs.remove(key);
        if (removed) {
            onChange.run();
        }
        return removed;
    }

    public void clear() {
        boolean any = !raw.isEmpty() || !live.isEmpty() || !quarantined.isEmpty();
        raw.clear();
        live.clear();
        codecs.clear();
        quarantined.clear();
        if (any) {
            onChange.run();
        }
    }

    public boolean isEmpty() {
        return raw.isEmpty() && live.isEmpty() && quarantined.isEmpty();
    }

    public Map<String, JsonObject> encodeAll() {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (String key : keys()) {
            Object value = live.get(key);
            out.put(key, value != null ? encodeLive(key, value) : raw.get(key).deepCopy());
        }
        return out;
    }

    public Map<String, JsonObject> encodeQuarantined() {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        quarantined.forEach((key, json) -> out.put(key, json.deepCopy()));
        return out;
    }

    public void restoreRaw(String key, JsonObject json) {
        requireKey(key);
        live.remove(key);
        codecs.remove(key);
        raw.put(key, json.deepCopy());
    }

    public void restoreQuarantined(String key, JsonObject json) {
        requireKey(key);
        quarantined.put(key, json.deepCopy());
    }

    private <T> T decodeOrDefault(StateSection<T> section) {
        String key = section.key();
        JsonObject aside = quarantined.get(key);
        JsonObject stored = raw.get(key);
        T value = stored == null ? null : decodeOrSetAside(section, stored);
        if (aside != null) {
            T restored = value == null || isDefault(section, value) ? decodeAside(section, aside) : null;
            if (restored != null) {
                quarantined.remove(key);
                onChange.run();
                events.accept(key, Event.RESTORED, null);
                return restored;
            }
            if (value != null) {
                events.accept(key, Event.KEPT_ASIDE, null);
            }
        }
        return value != null ? value : Objects.requireNonNull(section.createDefault(), "Section '" + key + "' produced a null default");
    }

    private <T> T decodeOrSetAside(StateSection<T> section, JsonObject stored) {
        RuntimeException error = null;
        try {
            T decoded = section.decode(stored.deepCopy());
            if (decoded != null) {
                return decoded;
            }
        } catch (RuntimeException e) {
            error = e;
        }
        String key = section.key();
        String slot = key;
        for (int copy = 2; quarantined.containsKey(slot); copy++) {
            slot = key + ASIDE_SEPARATOR + copy;
        }
        quarantined.put(slot, stored);
        onChange.run();
        events.accept(key, Event.SET_ASIDE, error);
        return null;
    }

    private static <T> T decodeAside(StateSection<T> section, JsonObject aside) {
        try {
            T decoded = section.decode(aside.deepCopy());
            return decoded == null || isDefault(section, decoded) ? null : decoded;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static <T> boolean isDefault(StateSection<T> section, T value) {
        try {
            return section.encode(value).equals(section.encode(section.createDefault()));
        } catch (RuntimeException e) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private <T> JsonObject encodeLive(String key, T value) {
        StateSection<T> codec = (StateSection<T>) codecs.get(key);
        return codec.encode(value);
    }

    private static void requireKey(String key) {
        if (key == null || key.isEmpty()) {
            throw new IllegalArgumentException("Section key must not be empty");
        }
    }
}
