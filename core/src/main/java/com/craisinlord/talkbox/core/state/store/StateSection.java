package com.craisinlord.talkbox.core.state.store;

import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

public interface StateSection<T> {
    String key();

    T createDefault();

    T decode(JsonObject json);

    JsonObject encode(T value);

    static <T> StateSection<T> of(String key, Supplier<T> defaults, Function<JsonObject, T> decoder, Function<T, JsonObject> encoder) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(defaults, "defaults");
        Objects.requireNonNull(decoder, "decoder");
        Objects.requireNonNull(encoder, "encoder");
        if (key.isEmpty()) {
            throw new IllegalArgumentException("Section key must not be empty");
        }
        return new StateSection<>() {
            @Override
            public String key() {
                return key;
            }

            @Override
            public T createDefault() {
                return defaults.get();
            }

            @Override
            public T decode(JsonObject json) {
                return decoder.apply(json);
            }

            @Override
            public JsonObject encode(T value) {
                return encoder.apply(value);
            }

            @Override
            public String toString() {
                return "StateSection[" + key + "]";
            }
        };
    }
}
