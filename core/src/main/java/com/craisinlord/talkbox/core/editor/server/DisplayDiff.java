package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.parse.StableKeys;
import com.craisinlord.talkbox.core.load.parse.TextParsing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BooleanSupplier;

final class DisplayDiff {
    private static final String NODES = "nodes";
    private static final String TYPE = "type";
    private static final String LINES = "lines";
    private static final String CHOICES = "choices";
    private static final String PROMPT = "prompt";
    private static final String HINT = "locked_hint";
    private static final String MODE = "mode";
    private static final Set<String> ONCE = Set.of("once", "once_then_last");
    private static final Set<String> PROMPTED = Set.of("choice", "hand_in", "input");

    private final JsonElement named;
    private final BooleanSupplier powerful;

    private DisplayDiff(JsonElement named, BooleanSupplier powerful) {
        this.named = named;
        this.powerful = powerful;
    }

    static boolean isDisplayOnly(JsonObject before, JsonObject after) {
        if (!sameFieldsBut(Set.of(NODES), before, after)) {
            return false;
        }
        JsonElement old = before.get(NODES);
        JsonElement now = after.get(NODES);
        if (Objects.equals(old, now)) {
            return true;
        }
        if (old == null || now == null || !old.isJsonObject() || !now.isJsonObject() || !old.getAsJsonObject().keySet().equals(now.getAsJsonObject().keySet())) {
            return false;
        }
        DisplayDiff diff = new DisplayDiff(before.get("actions"),
                () -> PowerfulContent.isPowerfulDialogue(before) || PowerfulContent.isPowerfulDialogue(after));
        return old.getAsJsonObject().entrySet().stream().allMatch(entry -> diff.node(entry.getValue(), now.getAsJsonObject().get(entry.getKey())));
    }

    private boolean node(JsonElement before, JsonElement after) {
        if (before.equals(after)) {
            return true;
        }
        if (!before.isJsonObject() && !after.isJsonObject()) {
            return lines(before, after, false);
        }
        if (!before.isJsonObject() || !after.isJsonObject()) {
            return false;
        }
        JsonObject old = before.getAsJsonObject();
        JsonObject now = after.getAsJsonObject();
        String type = old.has(TYPE) && old.get(TYPE).isJsonPrimitive() ? old.get(TYPE).getAsString() : LINES;
        if (type.equals(LINES)) {
            boolean once = old.has(MODE) && old.get(MODE).isJsonPrimitive() && ONCE.contains(old.get(MODE).getAsString().toLowerCase(Locale.ROOT));
            return sameFieldsBut(Set.of(LINES), old, now) && old.has(LINES) && now.has(LINES) && lines(old.get(LINES), now.get(LINES), once);
        }
        if (!PROMPTED.contains(type) || !sameFieldsBut(Set.of(PROMPT, CHOICES), old, now) || !text(old.get(PROMPT), now.get(PROMPT))) {
            return false;
        }
        return type.equals("choice") ? choices(old.get(CHOICES), now.get(CHOICES)) : Objects.equals(old.get(CHOICES), now.get(CHOICES));
    }

    private boolean lines(JsonElement before, JsonElement after, boolean once) {
        JsonArray old = list(before);
        JsonArray now = list(after);
        if (old.size() != now.size()) {
            return false;
        }
        List<String> oldKeys = StableKeys.assign(old, StableKeys::text);
        List<String> newKeys = StableKeys.assign(now, StableKeys::text);
        for (int i = 0; i < old.size(); i++) {
            if (!element(old.get(i), now.get(i), Set.of())) {
                return false;
            }
            if (oldKeys.get(i).equals(newKeys.get(i)) && !idMatches(old.get(i), now.get(i), oldKeys.get(i))) {
                return false;
            }
        }
        return oldKeys.equals(newKeys) || !once && !powerful.getAsBoolean();
    }

    private boolean choices(JsonElement before, JsonElement after) {
        if (before == null || after == null || !before.isJsonArray() || !after.isJsonArray() || before.getAsJsonArray().size() != after.getAsJsonArray().size()) {
            return false;
        }
        JsonArray old = before.getAsJsonArray();
        JsonArray now = after.getAsJsonArray();
        List<String> keys = StableKeys.assign(old, StableKeys::text);
        if (!keys.equals(StableKeys.assign(now, StableKeys::text))) {
            return false;
        }
        for (int i = 0; i < old.size(); i++) {
            if (!old.get(i).isJsonObject() || !now.get(i).isJsonObject() || !element(old.get(i), now.get(i), Set.of(HINT))
                    || !text(old.get(i).getAsJsonObject().get(HINT), now.get(i).getAsJsonObject().get(HINT))) {
                return false;
            }
        }
        return true;
    }

    private static boolean idMatches(JsonElement before, JsonElement after, String key) {
        return id(before) == null || id(after) == null || id(before).equals(id(after)) || key.equals(id(after));
    }

    private static String id(JsonElement element) {
        return StableKeys.isNamed(element) ? element.getAsJsonObject().get(StableKeys.FIELD).toString() : null;
    }

    private boolean element(JsonElement before, JsonElement after, Set<String> texts) {
        if (before.equals(after)) {
            return true;
        }
        JsonObject old = object(before);
        JsonObject now = object(after);
        if (old == null || now == null) {
            return false;
        }
        Set<String> free = new TreeSet<>(texts);
        free.addAll(Set.of(StableKeys.FIELD, TextParsing.TEXT, TextParsing.FALLBACK));
        if (!sameFieldsBut(free, old, now) || !idKind(old) || !idKind(now)) {
            return false;
        }
        if (old.has(TextParsing.TRANSLATE)) {
            return !old.has(TextParsing.TEXT) && !now.has(TextParsing.TEXT) && fallback(old, now);
        }
        return !old.has(TextParsing.FALLBACK) && !now.has(TextParsing.FALLBACK) && text(old.get(TextParsing.TEXT), now.get(TextParsing.TEXT));
    }

    private static boolean idKind(JsonObject object) {
        JsonElement id = object.get(StableKeys.FIELD);
        return id == null || id.isJsonNull() || string(id) != null;
    }

    private static JsonObject object(JsonElement element) {
        if (element.isJsonObject()) {
            return element.getAsJsonObject();
        }
        if (string(element) == null) {
            return null;
        }
        JsonObject object = new JsonObject();
        object.add(TextParsing.TEXT, element);
        return object;
    }

    private boolean text(JsonElement before, JsonElement after) {
        if (Objects.equals(before, after)) {
            return true;
        }
        if (before == null || after == null) {
            return false;
        }
        if (before.isJsonObject() && after.isJsonObject()) {
            return sameFieldsBut(Set.of(TextParsing.FALLBACK), before.getAsJsonObject(), after.getAsJsonObject())
                    && fallback(before.getAsJsonObject(), after.getAsJsonObject());
        }
        return string(before) != null && string(after) != null && sameCues(string(before), string(after));
    }

    private boolean fallback(JsonObject before, JsonObject after) {
        JsonElement old = before.get(TextParsing.FALLBACK);
        JsonElement now = after.get(TextParsing.FALLBACK);
        if (Objects.equals(old, now)) {
            return true;
        }
        boolean texts = (absent(old) || string(old) != null) && (absent(now) || string(now) != null);
        return texts && sameCues(absent(old) ? "" : string(old), absent(now) ? "" : string(now));
    }

    private boolean sameCues(String before, String after) {
        return PowerfulContent.signature(before, named).equals(PowerfulContent.signature(after, named));
    }

    private static boolean absent(JsonElement json) {
        return json == null || json.isJsonNull();
    }

    private static String string(JsonElement json) {
        return json instanceof JsonPrimitive primitive && primitive.isString() ? primitive.getAsString() : null;
    }

    private static JsonArray list(JsonElement json) {
        if (json.isJsonArray()) {
            return json.getAsJsonArray();
        }
        JsonArray single = new JsonArray();
        single.add(json);
        return single;
    }

    private static boolean sameFieldsBut(Set<String> free, JsonObject before, JsonObject after) {
        Set<String> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        keys.removeAll(free);
        return keys.stream().allMatch(key -> before.has(key) && after.has(key) && before.get(key).equals(after.get(key)));
    }
}
