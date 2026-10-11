package com.craisinlord.talkbox.core.logic.expr;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;

public final class FunctionRegistry {
    private static final FunctionRegistry STANDARD = createStandard();

    private final Map<String, FunctionDefinition> functions = new ConcurrentHashMap<>();

    public static FunctionRegistry standard() {
        return STANDARD;
    }

    public static FunctionRegistry withStandardFunctions() {
        return STANDARD.copy();
    }

    private static FunctionRegistry createStandard() {
        FunctionRegistry registry = new FunctionRegistry();
        StandardFunctions.install(registry);
        return registry;
    }

    public FunctionRegistry register(String name, int minArgs, int maxArgs, ExpressionFunction body) {
        return register(new FunctionDefinition(name, minArgs, maxArgs, false, body));
    }

    public FunctionRegistry registerWithReference(String name, int minArgs, int maxArgs, ExpressionFunction body) {
        return register(new FunctionDefinition(name, minArgs, maxArgs, true, body));
    }

    public FunctionRegistry register(FunctionDefinition definition) {
        if (functions.putIfAbsent(definition.name(), definition) != null) {
            throw new IllegalStateException("Duplicate expression function: " + definition.name());
        }
        return this;
    }

    public Optional<FunctionDefinition> find(String name) {
        return Optional.ofNullable(functions.get(name));
    }

    public boolean contains(String name) {
        return functions.containsKey(name);
    }

    public Set<String> names() {
        return Collections.unmodifiableSet(new TreeSet<>(functions.keySet()));
    }

    public FunctionRegistry copy() {
        FunctionRegistry copy = new FunctionRegistry();
        copy.functions.putAll(functions);
        return copy;
    }
}
