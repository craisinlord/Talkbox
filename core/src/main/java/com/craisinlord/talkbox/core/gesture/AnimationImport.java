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
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class AnimationImport {
    private static final String SUFFIX = ".animation";
    private static final String HOLD = "hold_on_last_frame";
    private static final String BIPED = "biped";
    private static final Map<String, GestureChannel[]> BONES = Map.of(
            "head", new GestureChannel[] {GestureChannel.HEAD, GestureChannel.HEAD_MOVE},
            "body", new GestureChannel[] {GestureChannel.BODY, GestureChannel.BODY_MOVE},
            "torso", new GestureChannel[] {GestureChannel.BODY, GestureChannel.BODY_MOVE},
            "rightarm", new GestureChannel[] {GestureChannel.RIGHT_ARM, GestureChannel.RIGHT_ARM_MOVE},
            "leftarm", new GestureChannel[] {GestureChannel.LEFT_ARM, GestureChannel.LEFT_ARM_MOVE},
            "rightleg", new GestureChannel[] {GestureChannel.RIGHT_LEG, GestureChannel.RIGHT_LEG_MOVE},
            "leftleg", new GestureChannel[] {GestureChannel.LEFT_LEG, GestureChannel.LEFT_LEG_MOVE},
            "root", new GestureChannel[] {null, GestureChannel.MOVE},
            "waist", new GestureChannel[] {null, GestureChannel.MOVE});

    private final ParseContext ctx;
    private final Set<GestureChannel> used = new LinkedHashSet<>();
    private final List<GestureTrack> tracks = new ArrayList<>();
    private final Set<String> ignored = new LinkedHashSet<>();
    private float end;

    private AnimationImport(ParseContext ctx) {
        this.ctx = ctx;
    }

    static GestureParser.Motion read(String reference, Map<TbId, JsonObject> animations, ParseContext ctx) throws ContentException {
        int hash = reference.indexOf('#');
        TbId file = JsonFields.parseId(hash < 0 ? reference : reference.substring(0, hash), ctx);
        JsonObject json = animations.get(file);
        if (json == null) {
            json = animations.get(file.withPath(file.path() + SUFFIX));
        }
        if (json == null) {
            throw ctx.fail("No animation file " + file + " (expected assets/" + file.namespace() + "/talkbox/animations/" + file.path() + SUFFIX + ".json)");
        }
        JsonObject all = JsonFields.optObject(json, "animations", ctx);
        if (all == null || all.size() == 0) {
            throw ctx.fail(file + " has no animations");
        }
        String name = hash < 0 ? null : reference.substring(hash + 1).trim();
        if (name == null) {
            if (all.size() > 1) {
                throw ctx.fail(file + " has " + all.size() + " animations; name one, like " + file + "#" + all.keySet().iterator().next());
            }
            name = all.keySet().iterator().next();
        }
        if (!all.has(name)) {
            throw ctx.fail(file + " has no animation '" + name + "'" + Suggestions.didYouMean(name, all.keySet()));
        }
        return new AnimationImport(ctx).animation(JsonFields.object(all.get(name), ctx));
    }

    private GestureParser.Motion animation(JsonObject json) throws ContentException {
        JsonObject bones = JsonFields.optObject(json, "bones", ctx);
        if (bones != null) {
            for (Map.Entry<String, JsonElement> bone : bones.entrySet()) {
                bone(bone.getKey(), JsonFields.object(bone.getValue(), ctx.at(bone.getKey())));
            }
        }
        if (!ignored.isEmpty()) {
            ctx.warn("Not used on an NPC: " + String.join(", ", ignored));
        }
        if (tracks.isEmpty()) {
            throw ctx.fail("The animation moves none of head, body, rightArm, leftArm, rightLeg and leftLeg");
        }
        JsonElement length = json.get("animation_length");
        float seconds = length == null ? end : (float) JsonFields.asNumber(length, ctx.at("animation_length"));
        if (!(seconds > 0f && seconds <= GestureParser.MAX_SECONDS)) {
            seconds = end;
        }
        JsonElement loop = json.get("loop");
        boolean repeats = loop != null && loop.isJsonPrimitive() && !loop.getAsString().equals(HOLD) && Boolean.parseBoolean(loop.getAsString());
        return new GestureParser.Motion(tracks, seconds, repeats);
    }

    private void bone(String name, JsonObject json) throws ContentException {
        GestureChannel[] channels = BONES.get(normalized(name));
        if (channels == null) {
            ignored.add("bone " + name);
            return;
        }
        ParseContext at = ctx.at(name);
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            GestureChannel channel = switch (entry.getKey()) {
                case "rotation" -> channels[0];
                case "position" -> channels[1];
                default -> null;
            };
            if (channel == null) {
                ignored.add(name + " " + entry.getKey());
            } else if (!used.add(channel)) {
                at.at(entry.getKey()).warn("Another bone already moves this part; ignored");
            } else {
                track(channel, entry.getValue(), at.at(entry.getKey()));
            }
        }
    }

    static String normalized(String bone) {
        StringBuilder plain = new StringBuilder();
        for (char c : bone.toLowerCase(Locale.ROOT).toCharArray()) {
            if (c != '_' && c != '-' && c != ' ') {
                plain.append(c);
            }
        }
        return plain.indexOf(BIPED) == 0 ? plain.substring(BIPED.length()) : plain.toString();
    }

    private void track(GestureChannel channel, JsonElement json, ParseContext at) {
        try {
            List<GestureTrack.Key> keys = keys(channel, json, at);
            if (keys.isEmpty()) {
                return;
            }
            GestureTrack track = new GestureTrack(channel, keys);
            tracks.add(track);
            end = Math.max(end, track.end());
        } catch (ContentException e) {
            at.warn(e.rawMessage() + "; the rest of the animation still plays");
        }
    }

    private static List<GestureTrack.Key> keys(GestureChannel channel, JsonElement json, ParseContext at) throws ContentException {
        if (!json.isJsonObject()) {
            return List.of(new GestureTrack.Key(0f, vector(channel, json, at), GestureEase.LINEAR));
        }
        JsonObject object = json.getAsJsonObject();
        if (object.has("vector") || object.has("post") || object.has("pre")) {
            return List.of(frame(channel, 0f, object, at));
        }
        TreeMap<Float, GestureTrack.Key> sorted = new TreeMap<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            ParseContext frameAt = at.at(entry.getKey());
            float time = GestureParser.time(entry.getKey(), frameAt);
            JsonElement value = entry.getValue();
            sorted.put(time, value.isJsonObject() ? frame(channel, time, value.getAsJsonObject(), frameAt)
                    : new GestureTrack.Key(time, vector(channel, value, frameAt), GestureEase.LINEAR));
        }
        List<GestureTrack.Key> keys = new ArrayList<>();
        GestureTrack.Key previous = null;
        for (GestureTrack.Key key : sorted.values()) {
            boolean smooth = previous != null && previous.ease() == GestureEase.SMOOTH && key.ease() == GestureEase.LINEAR;
            keys.add(smooth ? new GestureTrack.Key(key.time(), key.arriving(), key.leaving(), GestureEase.SMOOTH) : key);
            previous = key;
        }
        return keys;
    }

    private static GestureTrack.Key frame(GestureChannel channel, float time, JsonObject json, ParseContext at) throws ContentException {
        JsonElement post = first(json, "post", "vector", "pre");
        JsonElement pre = first(json, "pre", "vector", "post");
        if (post == null) {
            throw at.fail("A keyframe needs \"post\", \"pre\" or \"vector\"");
        }
        float[] leaving = vector(channel, post, at);
        float[] arriving = pre == post ? leaving : vector(channel, pre, at);
        JsonElement mode = first(json, "lerp_mode", "easing");
        GestureEase ease = mode != null && JsonFields.isString(mode) ? GestureEase.ofAnimation(mode.getAsString()) : GestureEase.LINEAR;
        return new GestureTrack.Key(time, arriving, leaving, ease);
    }

    private static JsonElement first(JsonObject json, String... keys) {
        String found = JsonFields.firstPresent(json, keys);
        return found == null ? null : json.get(found);
    }

    private static float[] vector(GestureChannel channel, JsonElement json, ParseContext at) throws ContentException {
        JsonElement value = json;
        if (value.isJsonObject()) {
            value = first(value.getAsJsonObject(), "vector", "post", "pre");
        }
        float[] result = new float[channel.size()];
        if (value != null && value.isJsonPrimitive()) {
            Arrays.fill(result, number(channel, value, at));
            return result;
        }
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != channel.size()) {
            throw at.fail("Expected [x, y, z] but found " + json);
        }
        JsonArray array = value.getAsJsonArray();
        for (int i = 0; i < result.length; i++) {
            result[i] = number(channel, array.get(i), at);
        }
        return result;
    }

    private static float number(GestureChannel channel, JsonElement json, ParseContext at) throws ContentException {
        if (JsonFields.isNumber(json)) {
            return GestureParser.limited(channel, json.getAsDouble(), at);
        }
        if (!JsonFields.isString(json)) {
            throw at.fail("Expected a number but found " + json);
        }
        double value;
        try {
            value = Double.parseDouble(json.getAsString().trim());
        } catch (NumberFormatException e) {
            throw at.fail("Molang expressions are not supported, so '" + json.getAsString() + "' cannot be used; bake it into numbers in Blockbench");
        }
        return GestureParser.limited(channel, value, at);
    }
}
