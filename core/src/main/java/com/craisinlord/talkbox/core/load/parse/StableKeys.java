package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.load.Fingerprints;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

public final class StableKeys {
    public static final String FIELD = "id";
    public static final String PREFIX = "_";
    private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz234567";
    private static final int LENGTH = 8;
    private static final int BITS = 5;

    private StableKeys() {}

    public static List<String> assign(JsonElement json, Function<JsonElement, String> identity) {
        JsonArray array = json.isJsonArray() ? json.getAsJsonArray() : single(json);
        Set<String> taken = new HashSet<>();
        for (JsonElement element : array) {
            String explicit = explicit(element);
            if (explicit != null) {
                taken.add(explicit);
            }
        }
        List<String> keys = new ArrayList<>(array.size());
        for (JsonElement element : array) {
            String explicit = explicit(element);
            if (explicit != null) {
                keys.add(explicit);
                continue;
            }
            String base = fingerprint(identity.apply(element));
            String key = base;
            for (int copy = 2; !taken.add(key); copy++) {
                key = base + "-" + copy;
            }
            keys.add(key);
        }
        return keys;
    }

    public static boolean isNamed(JsonElement element) {
        return element != null && element.isJsonObject() && element.getAsJsonObject().get(FIELD) != null
                && !element.getAsJsonObject().get(FIELD).isJsonNull();
    }

    public static String fingerprint(String identity) {
        byte[] digest = Fingerprints.digest(identity);
        long bits = 0;
        for (int i = 0; i < LENGTH * BITS / Byte.SIZE; i++) {
            bits = bits << Byte.SIZE | digest[i] & 0xFF;
        }
        StringBuilder key = new StringBuilder(PREFIX);
        for (int i = LENGTH - 1; i >= 0; i--) {
            key.append(ALPHABET.charAt((int) (bits >>> i * BITS & 31)));
        }
        return key.toString();
    }

    public static String text(JsonElement json) {
        if (isString(json)) {
            return "text " + json.getAsString();
        }
        if (json == null || !json.isJsonObject()) {
            return "";
        }
        JsonObject object = json.getAsJsonObject();
        if (isString(object.get(TextParsing.TRANSLATE))) {
            return "key " + object.get(TextParsing.TRANSLATE).getAsString();
        }
        JsonElement text = object.get(TextParsing.TEXT);
        return text == null ? "" : text(text);
    }

    public static String entry(JsonElement json) {
        return "goto " + field(json, "goto");
    }

    public static String bark(JsonElement json) {
        JsonElement lines = json.isJsonObject() ? json.getAsJsonObject().get("lines") : null;
        if (lines != null && lines.isJsonArray()) {
            return "bark " + (lines.getAsJsonArray().isEmpty() ? "" : text(lines.getAsJsonArray().get(0)));
        }
        return "bark " + text(lines);
    }

    public static String trigger(JsonElement json) {
        return "trigger " + field(json, "event") + " " + field(json, "start");
    }

    private static String field(JsonElement json, String name) {
        JsonElement value = json.isJsonObject() ? json.getAsJsonObject().get(name) : null;
        return value == null ? "" : canonical(value);
    }

    private static String canonical(JsonElement json) {
        if (json.isJsonArray()) {
            StringBuilder out = new StringBuilder("[");
            json.getAsJsonArray().forEach(element -> out.append(canonical(element)).append(','));
            return out.append(']').toString();
        }
        if (json.isJsonObject()) {
            TreeMap<String, String> fields = new TreeMap<>();
            json.getAsJsonObject().entrySet().forEach(entry -> fields.put(entry.getKey(), canonical(entry.getValue())));
            return fields.toString();
        }
        return json.toString();
    }

    private static String explicit(JsonElement element) {
        return isNamed(element) && isString(element.getAsJsonObject().get(FIELD)) ? element.getAsJsonObject().get(FIELD).getAsString() : null;
    }

    private static boolean isString(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
    }

    private static JsonArray single(JsonElement json) {
        JsonArray array = new JsonArray();
        array.add(json);
        return array;
    }
}
