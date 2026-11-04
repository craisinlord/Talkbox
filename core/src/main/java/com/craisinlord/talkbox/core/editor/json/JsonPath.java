package com.craisinlord.talkbox.core.editor.json;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record JsonPath(List<Step> steps) {
    public static final JsonPath ROOT = new JsonPath(List.of());

    public sealed interface Step {}

    public record Key(String name) implements Step {
        public Key {
            Objects.requireNonNull(name, "name");
        }

        @Override
        public String toString() {
            return name.replace("~", "~0").replace("/", "~1");
        }
    }

    public record Index(int index) implements Step {
        public Index {
            if (index < 0) {
                throw new IllegalArgumentException("index " + index);
            }
        }

        @Override
        public String toString() {
            return "[" + index + "]";
        }
    }

    public JsonPath {
        steps = List.copyOf(steps);
    }

    public static JsonPath of(String... keys) {
        JsonPath path = ROOT;
        for (String key : keys) {
            path = path.key(key);
        }
        return path;
    }

    public JsonPath key(String name) {
        return then(new Key(name));
    }

    public JsonPath index(int index) {
        return then(new Index(index));
    }

    public boolean isRoot() {
        return steps.isEmpty();
    }

    public JsonPath parent() {
        if (isRoot()) {
            throw new IllegalStateException("The root has no parent");
        }
        return new JsonPath(steps.subList(0, steps.size() - 1));
    }

    public Step last() {
        if (isRoot()) {
            throw new IllegalStateException("The root has no last step");
        }
        return steps.get(steps.size() - 1);
    }

    private JsonPath then(Step step) {
        List<Step> longer = new ArrayList<>(steps);
        longer.add(step);
        return new JsonPath(longer);
    }

    @Override
    public String toString() {
        StringBuilder out = new StringBuilder();
        for (Step step : steps) {
            if (step instanceof Key) {
                out.append('/');
            }
            out.append(step);
        }
        return out.toString();
    }
}
