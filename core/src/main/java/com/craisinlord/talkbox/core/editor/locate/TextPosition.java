package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.editor.json.JsonEdit;
import com.craisinlord.talkbox.core.editor.json.JsonEditException;
import com.craisinlord.talkbox.core.editor.json.JsonPath;
import com.craisinlord.talkbox.core.load.parse.StableKeys;
import com.craisinlord.talkbox.core.load.parse.TextParsing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class TextPosition {
    static final String LINES = "lines";
    static final String CHOICES = "choices";
    private static final String PROMPT = "prompt";
    private static final String HINT = "locked_hint";
    private static final Pattern PARAMETER = Pattern.compile("\\{param\\.([^{}]*)\\}");

    private enum Shape { VALUE, SHORT_ELEMENT, SHORT_NODE, OBJECT }

    private final Shape shape;
    private final JsonPath path;
    private final JsonElement value;

    private TextPosition(Shape shape, JsonPath path, JsonElement value) {
        this.shape = shape;
        this.path = path;
        this.value = value;
    }

    static Optional<JsonArray> list(JsonElement node, TextSlot.Kind kind) {
        JsonElement list = node;
        if (node.isJsonObject()) {
            list = node.getAsJsonObject().get(kind == TextSlot.Kind.LINE ? LINES : CHOICES);
        } else if (kind != TextSlot.Kind.LINE) {
            return Optional.empty();
        }
        if (list == null || list.isJsonNull()) {
            return Optional.empty();
        }
        if (list.isJsonArray()) {
            return Optional.of(list.getAsJsonArray());
        }
        JsonArray single = new JsonArray();
        single.add(list);
        return kind == TextSlot.Kind.LINE ? Optional.of(single) : Optional.empty();
    }

    static TextPosition find(JsonPath node, JsonElement json, TextSlot.Kind kind, int index) throws JsonEditException {
        if (kind == TextSlot.Kind.PROMPT) {
            return value(node, json, PROMPT);
        }
        JsonPath at = node;
        JsonElement list = json;
        if (json.isJsonObject()) {
            String field = kind == TextSlot.Kind.LINE ? LINES : CHOICES;
            at = node.key(field);
            list = json.getAsJsonObject().get(field);
        }
        boolean alone = list != null && !list.isJsonArray();
        JsonElement element = list == null ? null : alone ? list : index < list.getAsJsonArray().size() ? list.getAsJsonArray().get(index) : null;
        if (element == null) {
            throw new JsonEditException("The text is not where it was expected");
        }
        JsonPath place = alone ? at : at.index(index);
        if (kind == TextSlot.Kind.HINT) {
            return value(place, element, HINT);
        }
        if (isString(element)) {
            return new TextPosition(alone && !json.isJsonObject() ? Shape.SHORT_NODE : Shape.SHORT_ELEMENT, place, element);
        }
        if (!element.isJsonObject()) {
            throw new JsonEditException("The text is not where it was expected");
        }
        return new TextPosition(Shape.OBJECT, place, element);
    }

    static TextPosition parameter(JsonPath path, JsonElement value) throws JsonEditException {
        if (!isString(value) && !value.isJsonObject()) {
            throw new JsonEditException("The parameter is not a text");
        }
        return new TextPosition(Shape.VALUE, path, value);
    }

    private static TextPosition value(JsonPath holder, JsonElement json, String field) throws JsonEditException {
        JsonElement value = json.isJsonObject() ? json.getAsJsonObject().get(field) : null;
        if (value == null || !isString(value) && !value.isJsonObject()) {
            throw new JsonEditException("There is no text here to edit");
        }
        return new TextPosition(Shape.VALUE, holder.key(field), value);
    }

    boolean named() {
        return shape == Shape.VALUE || StableKeys.isNamed(value);
    }

    Optional<String> translateKey() {
        JsonObject translated = translated();
        JsonElement key = translated == null ? null : translated.get(TextParsing.TRANSLATE);
        return isString(key) ? Optional.of(key.getAsString()) : Optional.empty();
    }

    String text() throws JsonEditException {
        JsonObject translated = translated();
        if (translated != null) {
            JsonElement fallback = translated.get(TextParsing.FALLBACK);
            return isString(fallback) ? fallback.getAsString() : "";
        }
        JsonElement text = shape == Shape.OBJECT ? value.getAsJsonObject().get(TextParsing.TEXT) : value;
        if (!isString(text)) {
            throw new JsonEditException("There is no text here to edit");
        }
        return text.getAsString();
    }

    Optional<String> parameterName() throws JsonEditException {
        Matcher matcher = PARAMETER.matcher(text());
        return matcher.matches() ? Optional.of(matcher.group(1)) : Optional.empty();
    }

    List<JsonEdit> edits(String text, String id) throws JsonEditException {
        List<JsonEdit> edits = new ArrayList<>();
        JsonObject translated = translated();
        if (translated != null) {
            JsonPath holder = translatedPath();
            edits.add(isString(translated.get(TextParsing.FALLBACK)) ? new JsonEdit.ReplaceString(holder.key(TextParsing.FALLBACK), text)
                    : fallback(holder, translated, text));
        } else if (shape == Shape.OBJECT) {
            text();
            edits.add(new JsonEdit.ReplaceString(path.key(TextParsing.TEXT), text));
        } else if (shape == Shape.VALUE || id == null) {
            return List.of(new JsonEdit.ReplaceString(path, text));
        } else {
            JsonObject named = new JsonObject();
            named.addProperty(StableKeys.FIELD, id);
            named.addProperty(TextParsing.TEXT, text);
            if (shape == Shape.SHORT_NODE) {
                JsonArray lines = new JsonArray();
                lines.add(named);
                return List.of(new JsonEdit.Set(path, lines));
            }
            return List.of(new JsonEdit.Set(path, named));
        }
        if (id != null && !named()) {
            if (value.getAsJsonObject().has(StableKeys.FIELD)) {
                edits.add(new JsonEdit.Remove(path.key(StableKeys.FIELD)));
            }
            edits.add(new JsonEdit.Insert(path, 0, StableKeys.FIELD, new JsonPrimitive(id)));
        }
        return edits;
    }

    private static JsonEdit fallback(JsonPath holder, JsonObject translated, String text) {
        JsonPrimitive value = new JsonPrimitive(text);
        if (translated.has(TextParsing.FALLBACK)) {
            return new JsonEdit.Set(holder.key(TextParsing.FALLBACK), value);
        }
        int index = new ArrayList<>(translated.keySet()).indexOf(TextParsing.TRANSLATE) + 1;
        return new JsonEdit.Insert(holder, index, TextParsing.FALLBACK, value);
    }

    private JsonObject translated() {
        if (!value.isJsonObject()) {
            return null;
        }
        JsonObject object = value.getAsJsonObject();
        if (shape == Shape.VALUE || object.has(TextParsing.TRANSLATE)) {
            return object;
        }
        JsonElement text = object.get(TextParsing.TEXT);
        return text != null && text.isJsonObject() ? text.getAsJsonObject() : null;
    }

    private JsonPath translatedPath() {
        return shape == Shape.OBJECT && !value.getAsJsonObject().has(TextParsing.TRANSLATE) ? path.key(TextParsing.TEXT) : path;
    }

    private static boolean isString(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
    }
}
