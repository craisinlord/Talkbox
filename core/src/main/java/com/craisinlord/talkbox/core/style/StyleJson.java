package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

final class StyleJson {
    static final String SCHEMA = JsonFields.SCHEMA;
    static final String FORMAT = "format";

    private StyleJson() {}

    static JsonObject object(JsonElement element, ParseContext ctx) throws ContentException {
        return JsonFields.object(element, ctx);
    }

    static JsonObject optionalObject(JsonObject parent, String key, ParseContext ctx) throws ContentException {
        return JsonFields.optObject(parent, key, ctx);
    }

    static void requireFormat(JsonObject root, ParseContext ctx, int currentFormat) throws ContentException {
        JsonElement element = root.get(FORMAT);
        if (element == null || element.isJsonNull()) {
            throw ctx.at(FORMAT).fail("Missing \"format\" (current format is " + currentFormat + ")");
        }
        int format = integer(root, FORMAT, ctx, 0, 1, Integer.MAX_VALUE);
        if (format > currentFormat) {
            throw ctx.at(FORMAT).fail("Unsupported format " + format + " (newest supported is " + currentFormat + ")");
        }
    }

    static String string(JsonObject parent, String key, ParseContext ctx, String fallback) throws ContentException {
        return JsonFields.optString(parent, key, fallback, ctx);
    }

    static float number(JsonObject parent, String key, ParseContext ctx, float fallback, float min, float max)
            throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw ctx.at(key).fail("Expected a number");
        }
        float value = element.getAsFloat();
        if (Float.isNaN(value) || value < min || value > max) {
            throw ctx.at(key).fail("Expected a number within " + min + ".." + max + " but got " + element);
        }
        return value;
    }

    static int integer(JsonObject parent, String key, ParseContext ctx, int fallback, int min, int max)
            throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        return integerValue(element, ctx.at(key), min, max);
    }

    static int integerValue(JsonElement element, ParseContext ctx, int min, int max) throws ContentException {
        return JsonFields.asInt(element, min, max, ctx);
    }

    static boolean bool(JsonObject parent, String key, ParseContext ctx, boolean fallback) throws ContentException {
        return JsonFields.optBool(parent, key, fallback, ctx);
    }

    static TbId id(JsonObject parent, String key, ParseContext ctx, TbId fallback) throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        return idValue(element, ctx.at(key));
    }

    static TbId idValue(JsonElement element, ParseContext ctx) throws ContentException {
        return JsonFields.parseId(JsonFields.asString(element, ctx), ctx);
    }

    static int color(JsonObject parent, String key, ParseContext ctx, int fallback, ColorResolver resolver)
            throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        return colorValue(element, ctx.at(key), resolver);
    }

    static int colorValue(JsonElement element, ParseContext ctx, ColorResolver resolver) throws ContentException {
        if (!isString(element)) {
            throw ctx.fail("Expected a color string such as \"#ff5555\" or \"red\"");
        }
        OptionalInt color = resolver.resolve(element.getAsString());
        if (color.isEmpty()) {
            throw ctx.fail("Unknown color '" + element.getAsString() + "'");
        }
        return color.getAsInt();
    }

    static ColorSpec colorSpec(JsonObject parent, String key, ParseContext ctx) throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!isString(element) || !ColorSpec.isValid(element.getAsString().trim())) {
            throw ctx.at(key).fail("Invalid color '" + element + "'");
        }
        return new ColorSpec(element.getAsString().trim());
    }

    static Palette palette(JsonObject parent, String key, ParseContext ctx, Palette base) throws ContentException {
        JsonObject json = optionalObject(parent, key, ctx);
        if (json == null) {
            return base;
        }
        ParseContext paletteCtx = ctx.at(key);
        ColorResolver resolver = new ColorResolver(Palette.EMPTY, base);
        Map<String, Integer> colors = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String token = entry.getKey();
            if (!Palette.isValidToken(token)) {
                throw paletteCtx.at(token).fail("Invalid palette token name '" + token + "'");
            }
            colors.put(token, colorValue(entry.getValue(), paletteCtx.at(token), resolver));
        }
        return base.overlay(Palette.of(colors));
    }

    static Insets insets(JsonObject parent, String key, ParseContext ctx, Insets base) throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return base;
        }
        ParseContext insetCtx = ctx.at(key);
        if (element.isJsonPrimitive()) {
            return Insets.uniform(integerValue(element, insetCtx, 0, 4096));
        }
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.size() == 2) {
                int horizontal = integerValue(array.get(0), insetCtx.at(0), 0, 4096);
                int vertical = integerValue(array.get(1), insetCtx.at(1), 0, 4096);
                return new Insets(horizontal, vertical, horizontal, vertical);
            }
            if (array.size() == 4) {
                return new Insets(
                        integerValue(array.get(0), insetCtx.at(0), 0, 4096),
                        integerValue(array.get(1), insetCtx.at(1), 0, 4096),
                        integerValue(array.get(2), insetCtx.at(2), 0, 4096),
                        integerValue(array.get(3), insetCtx.at(3), 0, 4096));
            }
            throw insetCtx.fail("Expected 2 values [horizontal, vertical] or 4 values [left, top, right, bottom]");
        }
        JsonObject json = object(element, insetCtx);
        return new Insets(
                integer(json, "left", insetCtx, base.left(), 0, 4096),
                integer(json, "top", insetCtx, base.top(), 0, 4096),
                integer(json, "right", insetCtx, base.right(), 0, 4096),
                integer(json, "bottom", insetCtx, base.bottom(), 0, 4096));
    }

    static <E extends Enum<E>> E enumValue(JsonObject parent, String key, ParseContext ctx, E fallback, Class<E> type)
            throws ContentException {
        JsonElement element = parent.get(key);
        if (element == null || element.isJsonNull()) {
            return fallback;
        }
        return enumOf(element, ctx.at(key), type);
    }

    static <E extends Enum<E>> E enumOf(JsonElement element, ParseContext ctx, Class<E> type) throws ContentException {
        if (isString(element)) {
            String name = element.getAsString().trim().toUpperCase(Locale.ROOT);
            for (E constant : type.getEnumConstants()) {
                if (constant.name().equals(name)) {
                    return constant;
                }
            }
        }
        StringBuilder allowed = new StringBuilder();
        for (E constant : type.getEnumConstants()) {
            allowed.append(allowed.length() == 0 ? "" : ", ").append(constant.name().toLowerCase(Locale.ROOT));
        }
        throw ctx.fail("Expected one of [" + allowed + "] but got " + element);
    }

    static void warnUnknownKeys(JsonObject json, ParseContext ctx, Set<String> known) {
        JsonFields.warnUnknown(json, ctx, known);
    }

    static boolean isString(JsonElement element) {
        return JsonFields.isString(element);
    }
}
