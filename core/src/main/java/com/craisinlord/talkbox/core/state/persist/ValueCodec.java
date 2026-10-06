package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.store.VariableStore;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

public final class ValueCodec {
    private static final double MAX_EXACT_LONG = 9.007199254740992E15;

    private ValueCodec() {
    }

    public static JsonElement encode(Value value) {
        if (value instanceof Value.Num num) {
            double number = num.value();
            if (number == Math.rint(number) && Math.abs(number) <= MAX_EXACT_LONG) {
                return new JsonPrimitive((long) number);
            }
            return new JsonPrimitive(number);
        }
        if (value instanceof Value.Bool bool) {
            return new JsonPrimitive(bool.value());
        }
        return new JsonPrimitive(value.asString());
    }

    public static Optional<Value> decode(JsonElement element) {
        if (element instanceof JsonPrimitive primitive) {
            if (primitive.isBoolean()) {
                return Optional.of(Value.of(primitive.getAsBoolean()));
            }
            if (primitive.isNumber()) {
                return Optional.of(Value.of(primitive.getAsDouble()));
            }
            return Optional.of(Value.of(primitive.getAsString()));
        }
        return Optional.empty();
    }

    public static JsonObject encodeVariables(VariableStore variables) {
        JsonObject json = new JsonObject();
        variables.view().forEach((name, value) -> json.add(name, encode(value)));
        return json;
    }

    public static void decodeVariables(JsonObject json, VariableStore target, String path, Consumer<String> issues) {
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            Optional<Value> value = decode(entry.getValue());
            if (value.isPresent()) {
                target.set(entry.getKey(), value.get());
            } else {
                issues.accept(path + entry.getKey() + " is not a string, number or boolean; ignored");
            }
        }
    }
}
