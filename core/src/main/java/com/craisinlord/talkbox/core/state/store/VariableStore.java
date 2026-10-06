package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.Value;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class VariableStore {
    private final Map<String, Value> values = new LinkedHashMap<>();
    private final Map<String, Value> view = Collections.unmodifiableMap(values);
    private final Runnable onChange;

    public VariableStore(Runnable onChange) {
        this.onChange = Objects.requireNonNull(onChange, "onChange");
    }

    public Optional<Value> find(String name) {
        return Optional.ofNullable(values.get(name));
    }

    public void set(String name, Value value) {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(value, "value");
        Value previous = values.put(name, value);
        if (!value.equals(previous)) {
            onChange.run();
        }
    }

    public boolean remove(String name) {
        boolean removed = values.remove(name) != null;
        if (removed) {
            onChange.run();
        }
        return removed;
    }

    public void clear() {
        if (!values.isEmpty()) {
            values.clear();
            onChange.run();
        }
    }

    public boolean isEmpty() {
        return values.isEmpty();
    }

    public int size() {
        return values.size();
    }

    public Map<String, Value> view() {
        return view;
    }
}
