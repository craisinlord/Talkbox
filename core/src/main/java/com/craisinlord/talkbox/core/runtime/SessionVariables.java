package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.state.Variables;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class SessionVariables implements Variables {
    private final Variables base;
    private final Map<String, Value> session;

    SessionVariables(Variables base) {
        this(base, new LinkedHashMap<>());
    }

    private SessionVariables(Variables base, Map<String, Value> session) {
        this.base = Objects.requireNonNull(base, "base");
        this.session = session;
    }

    @Override
    public Variables unobserved() {
        return new SessionVariables(base.unobserved(), session);
    }

    @Override
    public Optional<Value> find(VariableRef ref) {
        if (ref.scope() == VariableScope.SESSION) {
            return Optional.ofNullable(session.get(ref.name()));
        }
        return base.find(ref);
    }

    @Override
    public void set(VariableRef ref, Value value) {
        Objects.requireNonNull(value, "value");
        if (ref.scope() == VariableScope.SESSION) {
            session.put(ref.name(), value);
        } else {
            base.set(ref, value);
        }
    }

    @Override
    public void remove(VariableRef ref) {
        if (ref.scope() == VariableScope.SESSION) {
            session.remove(ref.name());
        } else {
            base.remove(ref);
        }
    }

    void restore(String name, Value value) {
        session.put(name, value);
    }

    Map<String, Value> snapshot() {
        return Map.copyOf(session);
    }
}
