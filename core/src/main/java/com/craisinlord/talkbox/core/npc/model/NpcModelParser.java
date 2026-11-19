package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcModelParser {
    public static final String GEOMETRY_SUFFIX = ".geo.json";
    public static final String ANIMATION_SUFFIX = ".animation.json";
    public static final String TEXTURE_SUFFIX = ".png";
    public static final String FOLDER = "talkbox/models/";
    public static final String TEXTURE_FOLDER = "textures/entity/";
    public static final Set<String> KEYS = Set.of(JsonFields.SCHEMA, "format", "geometry", "texture", "animation_file", "animations", "gestures",
            "head", "right_item", "left_item", "scale", "shadow", "label_height", "eye_height", "blend");
    private static final String JSON_SUFFIX = ".json";
    private static final double MIN_SIZE = 0.01;
    private static final double MAX_SIZE = 64;
    private static final double MAX_BLEND_SECONDS = 5;

    private NpcModelParser() {}

    public static boolean isDefinition(TbId id) {
        return !id.path().endsWith(".geo") && !id.path().endsWith(".animation") && !id.path().endsWith(".animations");
    }

    public static NpcModelDefinition parse(TbId id, JsonObject json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, KEYS.toArray(new String[0]));
        int format = fields.optInt("format", 0);
        if (format < 1) {
            throw fields.at("format").fail("Missing \"format\" (current format is " + NpcModelDefinition.CURRENT_FORMAT + ")");
        }
        if (format > NpcModelDefinition.CURRENT_FORMAT) {
            throw fields.at("format").fail("Unsupported format " + format + " (newest supported is " + NpcModelDefinition.CURRENT_FORMAT + ")");
        }
        NpcModelDefinition definition = new NpcModelDefinition(
                id,
                file(fields, "geometry", id, FOLDER, GEOMETRY_SUFFIX, JSON_SUFFIX),
                file(fields, "texture", id, TEXTURE_FOLDER, TEXTURE_SUFFIX, TEXTURE_SUFFIX),
                file(fields, "animation_file", id, FOLDER, ANIMATION_SUFFIX, JSON_SUFFIX),
                fields.has("animation_file"),
                states(fields),
                gestures(fields),
                fields.optString("head", NpcModelDefinition.DEFAULT_HEAD),
                fields.optString("right_item", NpcModelDefinition.DEFAULT_RIGHT_ITEM),
                fields.optString("left_item", NpcModelDefinition.DEFAULT_LEFT_ITEM),
                size(fields, "scale", 1f, false),
                size(fields, "shadow", NpcModelDefinition.DEFAULT_SHADOW, true),
                size(fields, "label_height", NpcModelDefinition.UNSET, false),
                size(fields, "eye_height", NpcModelDefinition.UNSET, false),
                blend(fields));
        fields.finish();
        return definition;
    }

    private static TbId file(JsonFields fields, String key, TbId model, String folder, String suffix, String known) throws ContentException {
        String value = fields.optString(key);
        if (value == null) {
            return model.withPath(folder + model.path() + suffix);
        }
        TbId id = TbId.tryParse(value.trim(), model.namespace());
        if (id == null) {
            throw fields.at(key).fail("Invalid file id '" + value + "'");
        }
        return id.path().endsWith(known) ? id : id.withPath(id.path() + suffix);
    }

    private static Map<String, String> states(JsonFields fields) throws ContentException {
        Map<String, String> states = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : entries(fields, "animations")) {
            ParseContext ctx = fields.at("animations").at(entry.getKey());
            if (!ModelStates.KEYS.contains(entry.getKey())) {
                String closest = Suggestions.closest(entry.getKey(), ModelStates.KEYS);
                ctx.warn("Unknown state '" + entry.getKey() + "'" + (closest == null ? "" : " (did you mean '" + closest + "'?)"));
                continue;
            }
            states.put(entry.getKey(), animation(entry.getValue(), ctx));
        }
        return states;
    }

    private static Map<String, String> gestures(JsonFields fields) throws ContentException {
        Map<String, String> gestures = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : entries(fields, "gestures")) {
            gestures.put(gesture(entry.getKey()), animation(entry.getValue(), fields.at("gestures").at(entry.getKey())));
        }
        return gestures;
    }

    private static String gesture(String key) {
        return GestureCatalog.find(key).map(known -> known.name()).orElseGet(() -> GestureCatalog.normalize(key));
    }

    private static Iterable<Map.Entry<String, JsonElement>> entries(JsonFields fields, String key) throws ContentException {
        JsonObject object = fields.optObject(key);
        return object == null ? List.of() : object.entrySet();
    }

    private static String animation(JsonElement value, ParseContext ctx) throws ContentException {
        String name = JsonFields.asString(value, ctx).trim();
        if (name.isEmpty()) {
            throw ctx.fail("Expected an animation name, or \"" + ModelAnimations.NONE + "\"");
        }
        return name;
    }

    private static float size(JsonFields fields, String key, float fallback, boolean zeroAllowed) throws ContentException {
        if (!fields.has(key)) {
            return fallback;
        }
        double value = fields.optDouble(key, fallback);
        double least = zeroAllowed ? 0 : MIN_SIZE;
        if (!(value >= least && value <= MAX_SIZE)) {
            throw fields.at(key).fail("Must be " + (zeroAllowed ? "0" : MIN_SIZE) + " to " + (int) MAX_SIZE);
        }
        return (float) value;
    }

    private static int blend(JsonFields fields) throws ContentException {
        if (!fields.has("blend")) {
            return NpcModelDefinition.DEFAULT_BLEND_MILLIS;
        }
        double seconds = fields.optDouble("blend", 0);
        if (!(seconds >= 0 && seconds <= MAX_BLEND_SECONDS)) {
            throw fields.at("blend").fail("Must be 0 to " + (int) MAX_BLEND_SECONDS + " seconds");
        }
        return (int) Math.round(seconds * 1000);
    }
}
