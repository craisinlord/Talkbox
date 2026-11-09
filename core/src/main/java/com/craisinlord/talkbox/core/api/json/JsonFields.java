package com.craisinlord.talkbox.core.api.json;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class JsonFields {
    public static final String SCHEMA = "$schema";

    private final JsonObject json;
    private final ParseContext ctx;
    private final Set<String> known;

    protected JsonFields(JsonObject json, ParseContext ctx, Set<String> known) {
        this.json = json;
        this.ctx = ctx;
        this.known = known;
    }

    protected JsonFields(JsonFields other) {
        this(other.json, other.ctx, other.known);
    }

    public static JsonFields of(JsonElement element, ParseContext ctx, String... known) throws ContentException {
        return new JsonFields(object(element, ctx), ctx, new LinkedHashSet<>(List.of(known)));
    }

    public JsonObject json() {
        return json;
    }

    public ParseContext ctx() {
        return ctx;
    }

    public Set<String> known() {
        return Set.copyOf(known);
    }

    public ParseContext at(String key) {
        return ctx.at(key);
    }

    public boolean has(String key) {
        JsonElement value = get(key);
        return value != null && !value.isJsonNull();
    }

    public JsonElement get(String key) {
        if (!known.contains(key)) {
            throw new IllegalStateException("Field '" + key + "' is not declared for " + ctx.describe());
        }
        return json.get(key);
    }

    public JsonElement require(String key) throws ContentException {
        if (!has(key)) {
            throw missing(key, ctx);
        }
        return json.get(key);
    }

    public String requireString(String key) throws ContentException {
        return asString(require(key), at(key));
    }

    public String optString(String key) throws ContentException {
        return has(key) ? asString(json.get(key), at(key)) : null;
    }

    public String optString(String key, String fallback) throws ContentException {
        String value = optString(key);
        return value == null ? fallback : value;
    }

    public boolean optBool(String key, boolean fallback) throws ContentException {
        return has(key) ? asBool(json.get(key), at(key)) : fallback;
    }

    public double optDouble(String key, double fallback) throws ContentException {
        return has(key) ? asNumber(json.get(key), at(key)) : fallback;
    }

    public int optInt(String key, int fallback) throws ContentException {
        return has(key) ? asInt(json.get(key), at(key)) : fallback;
    }

    public long optLong(String key, long fallback) throws ContentException {
        return has(key) ? asLong(json.get(key), at(key)) : fallback;
    }

    public TbId requireId(String key) throws ContentException {
        return parseId(requireString(key), at(key));
    }

    public TbId optId(String key) throws ContentException {
        String value = optString(key);
        return value == null ? null : parseId(value, at(key));
    }

    public JsonObject optObject(String key) throws ContentException {
        return has(key) ? object(json.get(key), at(key)) : null;
    }

    public JsonArray optArray(String key) throws ContentException {
        return has(key) ? array(json.get(key), at(key)) : null;
    }

    public void finish() {
        warnUnknown(json, ctx, known);
    }

    public static void warnUnknown(JsonObject json, ParseContext ctx, Collection<String> known) {
        if (ctx.problems() == null) {
            return;
        }
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String key = entry.getKey();
            if (!known.contains(key)) {
                String suggestion = Suggestions.closest(key, known);
                ctx.at(key).warn("Unknown field \"" + key + "\"" + (suggestion == null ? "" : " (did you mean \"" + suggestion + "\"?)"));
            }
        }
    }

    public static ContentException missing(String key, ParseContext ctx) {
        return ctx.fail("Missing required field \"" + key + "\"");
    }

    public static boolean has(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return value != null && !value.isJsonNull();
    }

    public static String firstPresent(JsonObject obj, String... keys) {
        for (String key : keys) {
            if (has(obj, key)) {
                return key;
            }
        }
        return null;
    }

    public static boolean isString(JsonElement element) {
        return element != null && element.isJsonPrimitive() && ((JsonPrimitive) element).isString();
    }

    public static boolean isNumber(JsonElement element) {
        return element != null && element.isJsonPrimitive() && ((JsonPrimitive) element).isNumber();
    }

    public static JsonObject object(JsonElement element, ParseContext ctx) throws ContentException {
        if (element == null || !element.isJsonObject()) {
            throw ctx.fail(element == null || element.isJsonNull() ? "Expected an object" : "Expected an object but found " + element);
        }
        return element.getAsJsonObject();
    }

    public static JsonObject objectOrEmpty(JsonElement element, ParseContext ctx) throws ContentException {
        return element == null || element.isJsonNull() ? new JsonObject() : object(element, ctx);
    }

    public static JsonArray array(JsonElement element, ParseContext ctx) throws ContentException {
        if (element == null || !element.isJsonArray()) {
            throw ctx.fail("Expected an array");
        }
        return element.getAsJsonArray();
    }

    public static JsonElement require(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        if (!has(obj, key)) {
            throw missing(key, ctx);
        }
        return obj.get(key);
    }

    public static JsonObject optObject(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return has(obj, key) ? object(obj.get(key), ctx.at(key)) : null;
    }

    public static JsonArray optArray(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return has(obj, key) ? array(obj.get(key), ctx.at(key)) : null;
    }

    public static String asString(JsonElement value, ParseContext ctx) throws ContentException {
        if (!isString(value)) {
            throw ctx.fail("Expected a string");
        }
        return value.getAsString();
    }

    public static String asToken(JsonElement value, ParseContext ctx) throws ContentException {
        if (!isString(value)) {
            throw ctx.fail("Expected a string but found " + value);
        }
        String text = value.getAsString().trim();
        if (text.isEmpty()) {
            throw ctx.fail("Expected a non-empty string");
        }
        return text;
    }

    public static boolean asBool(JsonElement value, ParseContext ctx) throws ContentException {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw ctx.fail("Expected true or false");
        }
        return value.getAsBoolean();
    }

    public static double asNumber(JsonElement value, ParseContext ctx) throws ContentException {
        if (!isNumber(value)) {
            throw ctx.fail("Expected a number");
        }
        return value.getAsDouble();
    }

    public static long asLong(JsonElement value, ParseContext ctx) throws ContentException {
        if (!isNumber(value)) {
            throw ctx.fail("Expected a whole number");
        }
        double number = value.getAsDouble();
        if (number != Math.rint(number) || Double.isInfinite(number)) {
            throw ctx.fail("Expected a whole number but found " + value);
        }
        return value.getAsLong();
    }

    public static int asInt(JsonElement value, ParseContext ctx) throws ContentException {
        return asInt(value, Integer.MIN_VALUE, ctx);
    }

    public static int asInt(JsonElement value, int min, ParseContext ctx) throws ContentException {
        return asInt(value, min, Integer.MAX_VALUE, ctx);
    }

    public static int asInt(JsonElement value, int min, int max, ParseContext ctx) throws ContentException {
        if (!isNumber(value)) {
            throw ctx.fail("Expected a whole number");
        }
        double number = value.getAsDouble();
        if (number != Math.rint(number) || number > Integer.MAX_VALUE || number < Integer.MIN_VALUE) {
            throw ctx.fail("Expected a whole number but found " + value);
        }
        if (number < min || number > max) {
            throw ctx.fail(max == Integer.MAX_VALUE
                    ? "Expected a number >= " + min + " but found " + value
                    : "Expected a whole number within " + min + ".." + max + " but found " + value);
        }
        return (int) number;
    }

    public static String requireString(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return asString(require(obj, key, ctx), ctx.at(key));
    }

    public static String optString(JsonObject obj, String key, String fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asString(obj.get(key), ctx.at(key)) : fallback;
    }

    public static String requireToken(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return asToken(require(obj, key, ctx), ctx.at(key));
    }

    public static String optToken(JsonObject obj, String key, String fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asToken(obj.get(key), ctx.at(key)) : fallback;
    }

    public static boolean optBool(JsonObject obj, String key, boolean fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asBool(obj.get(key), ctx.at(key)) : fallback;
    }

    public static double requireDouble(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        return asNumber(require(obj, key, ctx), ctx.at(key));
    }

    public static double optDouble(JsonObject obj, String key, double fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asNumber(obj.get(key), ctx.at(key)) : fallback;
    }

    public static int requireInt(JsonObject obj, String key, int min, ParseContext ctx) throws ContentException {
        return asInt(require(obj, key, ctx), min, ctx.at(key));
    }

    public static int optInt(JsonObject obj, String key, int fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asInt(obj.get(key), ctx.at(key)) : fallback;
    }

    public static int optInt(JsonObject obj, String key, int fallback, int min, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asInt(obj.get(key), min, ctx.at(key)) : fallback;
    }

    public static long optLong(JsonObject obj, String key, long fallback, ParseContext ctx) throws ContentException {
        return has(obj, key) ? asLong(obj.get(key), ctx.at(key)) : fallback;
    }

    public static TbId requireId(JsonObject obj, String key, String defaultNamespace, ParseContext ctx) throws ContentException {
        return parseId(requireString(obj, key, ctx), defaultNamespace, ctx.at(key));
    }

    public static TbId optId(JsonObject obj, String key, String defaultNamespace, ParseContext ctx) throws ContentException {
        return has(obj, key) ? requireId(obj, key, defaultNamespace, ctx) : null;
    }

    public static TbId parseId(String value, ParseContext ctx) throws ContentException {
        return parseId(value, ctx.defaultNamespace(), ctx);
    }

    public static TbId parseId(String value, String defaultNamespace, ParseContext ctx) throws ContentException {
        TbId id = TbId.tryParse(value.trim(), defaultNamespace);
        if (id == null) {
            throw ctx.fail("Invalid id '" + value + "' (use namespace:path with a-z, 0-9, _ - . /)");
        }
        return id;
    }
}
