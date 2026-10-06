package com.craisinlord.talkbox.core.state.persist;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Consumer;

final class PersistJson {
    private PersistJson() {
    }

    static Optional<JsonObject> object(JsonObject parent, String key, String path, Consumer<String> issues) {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return Optional.empty();
        }
        if (!element.isJsonObject()) {
            issues.accept(path + key + " is not an object; ignored");
            return Optional.empty();
        }
        return Optional.of(element.getAsJsonObject());
    }

    static Optional<JsonArray> array(JsonObject parent, String key, String path, Consumer<String> issues) {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return Optional.empty();
        }
        if (!element.isJsonArray()) {
            issues.accept(path + key + " is not an array; ignored");
            return Optional.empty();
        }
        return Optional.of(element.getAsJsonArray());
    }

    static OptionalLong integer(JsonElement element) {
        if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double value = primitive.getAsDouble();
            if (value == Math.rint(value) && !Double.isInfinite(value)) {
                return OptionalLong.of(primitive.getAsLong());
            }
        }
        return OptionalLong.empty();
    }

    static Optional<String> string(JsonElement element) {
        if (element instanceof JsonPrimitive primitive && primitive.isString()) {
            return Optional.of(primitive.getAsString());
        }
        return Optional.empty();
    }

    static int clampToInt(long value) {
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, value));
    }
}
