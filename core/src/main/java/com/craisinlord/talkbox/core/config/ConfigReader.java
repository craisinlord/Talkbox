package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class ConfigReader {
    private final JsonObject json;
    private final String path;
    private final List<String> warnings;
    private final Set<String> known = new HashSet<>();

    ConfigReader(JsonObject json, String path, List<String> warnings) {
        this.json = json;
        this.path = path;
        this.warnings = warnings;
    }

    JsonElement element(String key) {
        return take(key);
    }

    boolean bool(String key, boolean fallback) {
        JsonElement element = take(key);
        if (element == null) {
            return fallback;
        }
        if (element instanceof JsonPrimitive primitive && primitive.isBoolean()) {
            return primitive.getAsBoolean();
        }
        return invalid(key, "a boolean", fallback);
    }

    int integer(String key, int fallback, int min, int max) {
        JsonElement element = take(key);
        if (element == null) {
            return fallback;
        }
        if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double value = primitive.getAsDouble();
            if (value == Math.rint(value)) {
                return (int) clamp(key, value, min, max);
            }
        }
        return invalid(key, "an integer", fallback);
    }

    double number(String key, double fallback, double min, double max) {
        JsonElement element = take(key);
        if (element == null) {
            return fallback;
        }
        if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double value = primitive.getAsDouble();
            if (Double.isFinite(value)) {
                return clamp(key, value, min, max);
            }
        }
        return invalid(key, "a number", fallback);
    }

    Optional<String> string(String key) {
        JsonElement element = take(key);
        if (element == null) {
            return Optional.empty();
        }
        if (element instanceof JsonPrimitive primitive && primitive.isString()) {
            return Optional.of(primitive.getAsString());
        }
        warnings.add(path + key + " must be a string; using default");
        return Optional.empty();
    }

    TbId id(String key, TbId fallback) {
        Optional<String> text = string(key);
        if (text.isEmpty()) {
            return fallback;
        }
        TbId parsed = TbId.tryParse(text.get(), TbId.DEFAULT_NAMESPACE);
        if (parsed == null) {
            warnings.add(path + key + " is not a valid id '" + text.get() + "'; using " + fallback);
            return fallback;
        }
        return parsed;
    }

    Optional<ConfigReader> child(String key) {
        JsonElement element = take(key);
        if (element == null) {
            return Optional.empty();
        }
        if (!element.isJsonObject()) {
            warnings.add(path + key + " must be an object; using defaults");
            return Optional.empty();
        }
        return Optional.of(new ConfigReader(element.getAsJsonObject(), path + key + ".", warnings));
    }

    Map<String, JsonElement> unknownEntries() {
        Map<String, JsonElement> unknown = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (!known.contains(entry.getKey())) {
                unknown.put(path + entry.getKey(), entry.getValue().deepCopy());
            }
        }
        return unknown;
    }

    private JsonElement take(String key) {
        known.add(key);
        JsonElement element = json.get(key);
        return element == null || element.isJsonNull() ? null : element;
    }

    private double clamp(String key, double value, double min, double max) {
        if (value < min || value > max) {
            double clamped = Math.max(min, Math.min(max, value));
            warnings.add(path + key + " = " + value + " is outside " + min + ".." + max + "; using " + clamped);
            return clamped;
        }
        return value;
    }

    private <T> T invalid(String key, String expected, T fallback) {
        warnings.add(path + key + " must be " + expected + "; using " + fallback);
        return fallback;
    }
}
