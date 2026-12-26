package com.craisinlord.talkbox.core.state;

import com.craisinlord.talkbox.core.api.Value;
import java.util.Optional;

public interface Variables {
    Optional<Value> find(VariableRef ref);

    void set(VariableRef ref, Value value);

    void remove(VariableRef ref);

    default Variables unobserved() {
        return this;
    }

    default Value get(VariableRef ref) {
        return find(ref).orElse(Value.ZERO);
    }

    default boolean isSet(VariableRef ref) {
        return find(ref).isPresent();
    }

    default double add(VariableRef ref, double delta) {
        double next = get(ref).asNumber() + delta;
        set(ref, Value.of(next));
        return next;
    }
}
