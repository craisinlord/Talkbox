package com.craisinlord.talkbox.core.gesture;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class GestureParser {
    public static final int CURRENT_FORMAT = 1;
    public static final int MAX_ALIASES = 16;
    public static final int MAX_KEYFRAMES = 4096;
    public static final float MAX_SECONDS = 60f;
    static final float MIN_SECONDS = 0.05f;
    static final float DEFAULT_FADE_IN = 0.25f;
    static final float DEFAULT_FADE_OUT = 0.35f;
    static final float LONGEST_DEFAULT_FADE = 1f / 3f;
    public static final Set<String> KEYS = Set.of(JsonFields.SCHEMA, "format", "duration", "fade_in", "fade_out", "loop", "aliases", "ease", "keyframes", "animation");
    static final Set<String> KEYFRAME_KEYS = Set.of("value", "ease");

    public record Parsed(Gesture gesture, List<TbId> aliases) {
        public Parsed {
            aliases = List.copyOf(aliases);
        }
    }

    record Motion(List<GestureTrack> tracks, float length, boolean loop) {
        int keyframes() {
            return tracks.stream().mapToInt(GestureTrack::keyCount).sum();
        }
    }

    private GestureParser() {}

    public static Set<String> parts() {
        return GestureChannel.BY_NAME.keySet();
    }

    public static Parsed parse(TbId id, JsonObject json, Map<TbId, JsonObject> animations, ParseContext ctx) throws ContentException {
        JsonFields.warnUnknown(json, ctx, KEYS);
        int format = JsonFields.requireInt(json, "format", 1, ctx);
        if (format > CURRENT_FORMAT) {
            throw ctx.at("format").fail("Unsupported format " + format + " (newest supported is " + CURRENT_FORMAT + ")");
        }
        if (JsonFields.has(json, "keyframes") == JsonFields.has(json, "animation")) {
            throw ctx.fail("A gesture needs either \"keyframes\" or \"animation\"");
        }
        Motion motion = JsonFields.has(json, "animation")
                ? AnimationImport.read(JsonFields.requireString(json, "animation", ctx), animations, ctx.at("animation"))
                : keyframes(JsonFields.optObject(json, "keyframes", ctx), ease(json, GestureEase.EASE_IN_OUT, ctx), ctx.at("keyframes"));
        if (motion.keyframes() > MAX_KEYFRAMES) {
            throw ctx.fail("A gesture can have at most " + MAX_KEYFRAMES + " keyframes, not " + motion.keyframes());
        }
        boolean loop = JsonFields.optBool(json, "loop", motion.loop(), ctx);
        float duration = seconds(json, "duration", motion.length(), MIN_SECONDS, ctx);
        float fadeIn = fade(json, "fade_in", DEFAULT_FADE_IN, duration, ctx);
        float fadeOut = fade(json, "fade_out", DEFAULT_FADE_OUT, duration, ctx);
        int durationMillis = Math.round(duration * 1000f);
        int fadeInMillis = Math.max(1, Math.round(fadeIn * 1000f));
        int fadeOutMillis = Math.max(1, Math.round(fadeOut * 1000f));
        if (fadeInMillis + fadeOutMillis > durationMillis) {
            throw ctx.fail("\"fade_in\" and \"fade_out\" together are longer than the gesture (" + duration + " s)");
        }
        Gesture gesture = new Gesture(id.toString(), durationMillis, fadeInMillis, fadeOutMillis,
                new KeyframeMotion(motion.tracks(), motion.length(), loop));
        return new Parsed(gesture, aliases(id, json, ctx));
    }

    private static float fade(JsonObject json, String key, float fallback, float duration, ParseContext ctx) throws ContentException {
        return seconds(json, key, Math.min(fallback, duration * LONGEST_DEFAULT_FADE), 0f, ctx);
    }

    private static float seconds(JsonObject json, String key, float fallback, float min, ParseContext ctx) throws ContentException {
        double value = JsonFields.optDouble(json, key, fallback, ctx);
        if (!(value >= min && value <= MAX_SECONDS)) {
            throw ctx.at(key).fail("Expected a number of seconds within " + min + ".." + MAX_SECONDS + " but got " + value);
        }
        return (float) value;
    }

    private static List<TbId> aliases(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.optArray(json, "aliases", ctx);
        if (array == null) {
            return List.of();
        }
        ParseContext at = ctx.at("aliases");
        if (array.size() > MAX_ALIASES) {
            throw at.fail("A gesture can have at most " + MAX_ALIASES + " aliases, not " + array.size());
        }
        Set<TbId> result = new LinkedHashSet<>();
        for (int i = 0; i < array.size(); i++) {
            TbId alias = JsonFields.parseId(JsonFields.asString(array.get(i), at.at(i)), id.namespace(), at.at(i));
            if (!alias.namespace().equals(id.namespace())) {
                throw at.at(i).fail("An alias must be in the gesture's own namespace '" + id.namespace() + "'");
            }
            result.add(alias);
        }
        return List.copyOf(result);
    }

    private static GestureEase ease(JsonObject json, GestureEase fallback, ParseContext ctx) throws ContentException {
        String name = JsonFields.optString(json, "ease", null, ctx);
        if (name == null) {
            return fallback;
        }
        GestureEase ease = GestureEase.byName(name);
        if (ease == null) {
            throw ctx.at("ease").fail("Unknown ease '" + name + "'; expected linear, step, smooth, ease_in, ease_out or ease_in_out");
        }
        return ease;
    }

    private static Motion keyframes(JsonObject json, GestureEase fallback, ParseContext ctx) throws ContentException {
        List<GestureTrack> tracks = new ArrayList<>();
        float length = 0f;
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            GestureChannel channel = GestureChannel.BY_NAME.get(entry.getKey());
            if (channel == null) {
                throw ctx.at(entry.getKey()).fail("Unknown part '" + entry.getKey() + "'"
                        + Suggestions.didYouMean(entry.getKey(), GestureChannel.BY_NAME.keySet()));
            }
            GestureTrack track = track(channel, entry.getValue(), fallback, ctx.at(entry.getKey()));
            tracks.add(track);
            length = Math.max(length, track.end());
        }
        if (tracks.isEmpty()) {
            throw ctx.fail("\"keyframes\" must move at least one part: " + String.join(", ", GestureChannel.BY_NAME.keySet()));
        }
        return new Motion(tracks, length, false);
    }

    private static GestureTrack track(GestureChannel channel, JsonElement json, GestureEase fallback, ParseContext ctx) throws ContentException {
        if (!json.isJsonObject()) {
            return new GestureTrack(channel, List.of(new GestureTrack.Key(0f, value(channel, json, ctx), fallback)));
        }
        TreeMap<Float, GestureTrack.Key> keys = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            ParseContext at = ctx.at(entry.getKey());
            float time = time(entry.getKey(), at);
            JsonElement value = entry.getValue();
            GestureEase ease = fallback;
            if (value.isJsonObject()) {
                JsonObject frame = value.getAsJsonObject();
                JsonFields.warnUnknown(frame, at, KEYFRAME_KEYS);
                ease = ease(frame, fallback, at);
                value = JsonFields.require(frame, "value", at);
            }
            if (keys.put(time, new GestureTrack.Key(time, value(channel, value, at), ease)) != null) {
                throw at.fail("Two keyframes at " + time + " seconds");
            }
        }
        if (keys.isEmpty()) {
            throw ctx.fail("Expected keyframes: times in seconds with their values");
        }
        return new GestureTrack(channel, List.copyOf(keys.values()));
    }

    static float time(String text, ParseContext ctx) throws ContentException {
        float time;
        try {
            time = Float.parseFloat(text.trim());
        } catch (NumberFormatException e) {
            throw ctx.fail("Expected a time in seconds but found '" + text + "'");
        }
        if (!(time >= 0f && time <= MAX_SECONDS)) {
            throw ctx.fail("Expected a time within 0.." + MAX_SECONDS + " seconds but found '" + text + "'");
        }
        return time + 0f;
    }

    private static float[] value(GestureChannel channel, JsonElement json, ParseContext ctx) throws ContentException {
        float[] result = new float[channel.size()];
        if (channel.size() == 1) {
            result[0] = number(channel, json, ctx);
            return result;
        }
        if (!json.isJsonArray() || json.getAsJsonArray().size() != channel.size()) {
            throw ctx.fail("Expected " + channel.expected() + " but found " + json);
        }
        for (int i = 0; i < result.length; i++) {
            result[i] = number(channel, json.getAsJsonArray().get(i), ctx.at(i));
        }
        return result;
    }

    private static float number(GestureChannel channel, JsonElement json, ParseContext ctx) throws ContentException {
        if (!JsonFields.isNumber(json)) {
            throw ctx.fail("Expected " + channel.expected() + " but found " + json);
        }
        return limited(channel, json.getAsDouble(), ctx);
    }

    static float limited(GestureChannel channel, double value, ParseContext ctx) throws ContentException {
        if (!(Math.abs(value) <= channel.limit())) {
            throw ctx.fail("Expected a number within -" + channel.limit() + ".." + channel.limit() + " but found " + value);
        }
        return (float) value;
    }
}
