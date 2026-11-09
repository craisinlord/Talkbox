package com.craisinlord.talkbox.core.api.text;

import java.util.Map;
import java.util.Optional;

public record TagValues(Optional<String> value, Map<String, String> attributes) {
    public TagValues {
        value = value == null ? Optional.empty() : value;
        attributes = Map.copyOf(attributes);
    }

    public float number(float fallback) {
        return value.map(text -> parse(text, "the value")).orElse(fallback);
    }

    public float number(String attribute, float fallback) {
        String text = attributes.get(attribute);
        return text == null ? fallback : parse(text, "'" + attribute + "'");
    }

    private static float parse(String text, String what) {
        try {
            float number = Float.parseFloat(text.trim());
            if (Float.isFinite(number)) {
                return number;
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected a number for " + what + " but found '" + text + "'", e);
        }
        throw new IllegalArgumentException("Expected a number for " + what + " but found '" + text + "'");
    }
}
