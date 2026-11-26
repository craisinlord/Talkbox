package com.craisinlord.talkbox.core.emote;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.OptionalInt;
import java.util.Set;

public final class EmoteParser {
    public static final int CURRENT_FORMAT = 1;
    public static final int MAX_FRAMES = 64;
    public static final int MAX_GLYPH_CODE_POINTS = 8;
    static final float MIN_SIZE = 1f;
    static final float MAX_SIZE = 64f;
    static final float MIN_FRAME_SECONDS = 0.01f;
    static final float DEFAULT_FRAME_SECONDS = 0.1f;
    static final float MIN_SECONDS = 0.05f;
    static final float MAX_SECONDS = EmoteCatalog.MAX_TICKS / 20f;
    public static final Set<String> KEYS = Set.of(JsonFields.SCHEMA, "format", "glyph", "color", "texture", "size", "frames", "frame_time", "loop", "duration",
            "bubble", "sound");
    static final Set<String> SOUND_KEYS = Set.of("sound", "volume", "pitch");

    private EmoteParser() {}

    public static EmoteCatalog.Style parse(JsonObject json, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(json, ctx, KEYS);
        int format = JsonFields.requireInt(json, "format", 1, ctx);
        if (format > CURRENT_FORMAT) {
            throw ctx.at("format").fail("Unsupported format " + format + " (newest supported is " + CURRENT_FORMAT + ")");
        }
        boolean textured = JsonFields.has(json, "texture");
        if (textured == JsonFields.has(json, "glyph")) {
            throw ctx.fail("An emote needs either \"glyph\" or \"texture\"");
        }
        float[] size = size(json.get("size"), ctx.at("size"));
        for (String key : new String[] {"frames", "frame_time", "loop"}) {
            if (!textured && JsonFields.has(json, key)) {
                ctx.at(key).warn("\"" + key + "\" only applies to a texture");
            }
        }
        if (textured && JsonFields.has(json, "color")) {
            ctx.at("color").warn("\"color\" only applies to a glyph");
        }
        EmoteCatalog.Picture picture = textured ? new EmoteCatalog.Picture(JsonFields.requireId(json, "texture", ctx.defaultNamespace(), ctx), size[0], size[1],
                JsonFields.has(json, "frames") ? JsonFields.asInt(json.get("frames"), 1, MAX_FRAMES, ctx.at("frames")) : 1,
                Math.round(number(json, "frame_time", DEFAULT_FRAME_SECONDS, MIN_FRAME_SECONDS, MAX_SECONDS, ctx) * 1000f),
                JsonFields.optBool(json, "loop", true, ctx)) : null;
        float seconds = number(json, "duration", EmoteCatalog.DEFAULT_TICKS / 20f, MIN_SECONDS, MAX_SECONDS, ctx);
        return new EmoteCatalog.Style(textured ? "" : glyph(json, ctx), color(json, ctx), size[1] / EmoteCatalog.LINE_HEIGHT, picture,
                Math.max(1, Math.round(seconds * 20f)), JsonFields.optBool(json, "bubble", true, ctx), sound(json, ctx));
    }

    private static String glyph(JsonObject json, ParseContext ctx) throws ContentException {
        String glyph = JsonFields.requireToken(json, "glyph", ctx);
        if (glyph.codePointCount(0, glyph.length()) > MAX_GLYPH_CODE_POINTS) {
            throw ctx.at("glyph").fail("A glyph can have at most " + MAX_GLYPH_CODE_POINTS + " characters");
        }
        return glyph;
    }

    private static int color(JsonObject json, ParseContext ctx) throws ContentException {
        String text = JsonFields.optString(json, "color", null, ctx);
        if (text == null) {
            return EmoteCatalog.LITERAL_COLOR;
        }
        OptionalInt color = ColorResolver.DEFAULT.resolve(text);
        if (color.isEmpty()) {
            throw ctx.at("color").fail("Unknown color '" + text + "'");
        }
        return color.getAsInt();
    }

    private static float[] size(JsonElement json, ParseContext ctx) throws ContentException {
        if (json == null || json.isJsonNull()) {
            return new float[] {EmoteCatalog.LINE_HEIGHT, EmoteCatalog.LINE_HEIGHT};
        }
        if (!json.isJsonArray()) {
            float size = limited(json, MIN_SIZE, MAX_SIZE, ctx);
            return new float[] {size, size};
        }
        JsonArray array = json.getAsJsonArray();
        if (array.size() != 2) {
            throw ctx.fail("Expected a number or [width, height]");
        }
        return new float[] {limited(array.get(0), MIN_SIZE, MAX_SIZE, ctx.at(0)), limited(array.get(1), MIN_SIZE, MAX_SIZE, ctx.at(1))};
    }

    private static EmoteCatalog.Sound sound(JsonObject json, ParseContext ctx) throws ContentException {
        JsonElement element = json.get("sound");
        if (element == null || element.isJsonNull()) {
            return null;
        }
        if (!element.isJsonObject()) {
            return new EmoteCatalog.Sound(id(element, ctx.at("sound")), 1f, 1f);
        }
        JsonObject sound = element.getAsJsonObject();
        ParseContext at = ctx.at("sound");
        JsonFields.warnUnknown(sound, at, SOUND_KEYS);
        return new EmoteCatalog.Sound(id(JsonFields.require(sound, "sound", at), at.at("sound")), number(sound, "volume", 1f, 0f, 4f, at),
                number(sound, "pitch", 1f, 0.5f, 2f, at));
    }

    private static TbId id(JsonElement json, ParseContext ctx) throws ContentException {
        return JsonFields.parseId(JsonFields.asString(json, ctx), ctx);
    }

    private static float number(JsonObject json, String key, float fallback, float min, float max, ParseContext ctx) throws ContentException {
        return JsonFields.has(json, key) ? limited(json.get(key), min, max, ctx.at(key)) : fallback;
    }

    private static float limited(JsonElement json, float min, float max, ParseContext ctx) throws ContentException {
        double value = JsonFields.asNumber(json, ctx);
        if (!(value >= min && value <= max)) {
            throw ctx.fail("Expected a number within " + min + ".." + max + " but got " + json);
        }
        return (float) value;
    }
}
