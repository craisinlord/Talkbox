package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.sequence.Easing;
import com.craisinlord.talkbox.core.sequence.SequenceEnums;
import com.craisinlord.talkbox.core.sequence.SequenceParser;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonObject;
import java.util.List;

public final class CameraStyleParser {
    public static final int CURRENT_FORMAT = 1;
    public static final List<String> KEYS = List.of(JsonFields.SCHEMA, "format", "base", "position", "look_at", "mirror", "side", "zoom", "distance",
            "height", "roll", "fov", "duration", "ease");
    static final double MAX_OFFSET = 32.0;
    static final double MAX_SECONDS = 60.0;

    interface Bases {
        CameraStyle base(TbId id, ParseContext ctx) throws ContentException;
    }

    private CameraStyleParser() {}

    static CameraStyle parse(TbId id, JsonObject json, ParseContext ctx, Bases bases) throws ContentException {
        JsonFields f = JsonFields.of(json, ctx, KEYS.toArray(new String[0]));
        if (JsonFields.asInt(f.require("format"), 1, f.at("format")) > CURRENT_FORMAT) {
            throw f.at("format").fail("Unsupported format (newest supported is " + CURRENT_FORMAT + ")");
        }
        if (CameraPresets.BUILT_IN.contains(id)) {
            throw ctx.fail("Built-in camera presets cannot be replaced");
        }
        ParseContext baseContext = f.at("base");
        String baseName = f.optString("base", CameraPresets.DEFAULT.toString());
        CameraStyle base = bases.base(JsonFields.parseId(baseName, TbId.DEFAULT_NAMESPACE, baseContext), baseContext);
        CameraTune tune = tune(f).over(base.tune());
        Float fov = f.has("fov") ? Float.valueOf((float) number(f, "fov", 0, CameraPresets.MIN_FOV, CameraPresets.MAX_FOV)) : base.fov();
        CameraMove move = move(f).over(base.move());
        FreeShot free = free(f);
        f.finish();
        if (free != null) {
            return new CameraStyle(CameraShape.FREE, null, free, tune, fov, move);
        }
        return new CameraStyle(base.shape(), base.view(), base.free(), tune, fov, move);
    }

    public static CameraTune tune(JsonFields f) throws ContentException {
        return new CameraTune(side(f), number(f, "zoom", 1, CameraTune.MIN_ZOOM, CameraTune.MAX_ZOOM),
                number(f, "distance", 1, CameraTune.MIN_DISTANCE, CameraTune.MAX_DISTANCE),
                number(f, "height", 0, -CameraTune.MAX_HEIGHT, CameraTune.MAX_HEIGHT),
                (float) number(f, "roll", 0, -CameraTune.MAX_ROLL, CameraTune.MAX_ROLL));
    }

    public static CameraSide side(JsonFields f) throws ContentException {
        return f.has("side") ? CameraSide.byKey(f.optString("side")).orElseThrow(() -> f.at("side").fail("Expected \"right\" or \"left\"")) : null;
    }

    public static double number(JsonFields f, String key, double fallback, double min, double max) throws ContentException {
        double value = f.optDouble(key, fallback);
        if (f.has(key) && !(value >= min && value <= max)) {
            throw f.at(key).fail("Expected a number within " + min + ".." + max + " but got " + value);
        }
        return value;
    }

    private static CameraMove move(JsonFields f) throws ContentException {
        Integer duration = f.has("duration") ? Integer.valueOf((int) Math.round(number(f, "duration", 0, 0, MAX_SECONDS) * 1000.0)) : null;
        String ease = f.optString("ease");
        Easing easing = ease == null ? null
                : Easing.byKey(ease).orElseThrow(() -> f.at("ease").fail("Unknown ease '" + ease + "' (linear, ease_in, ease_out, ease_in_out, smooth)"));
        return new CameraMove(duration, easing);
    }

    private static FreeShot free(JsonFields f) throws ContentException {
        if (!f.has("position")) {
            for (String key : List.of("look_at", "mirror")) {
                if (f.has(key)) {
                    throw f.at(key).fail("Only works together with \"position\"");
                }
            }
            return null;
        }
        JsonFields position = JsonFields.of(f.get("position"), f.at("position"), "from", "offset");
        FreeShot.Point from = point(position, "from");
        Vec3 offset = SequenceParser.vec(position.require("offset"), position.at("offset"));
        if (!(offset.length() <= MAX_OFFSET)) {
            throw position.at("offset").fail("The camera can be at most " + (int) MAX_OFFSET + " blocks away");
        }
        position.finish();
        FreeShot.Point lookAt = point(f, "look_at");
        if (from == lookAt && offset.length() < 1.0e-3) {
            throw position.at("offset").fail("The camera is at the point it looks at");
        }
        return new FreeShot(from, offset, lookAt, f.optBool("mirror", true));
    }

    private static FreeShot.Point point(JsonFields f, String key) throws ContentException {
        return SequenceEnums.byKey(FreeShot.Point.class, f.optString(key, "npc"))
                .orElseThrow(() -> f.at(key).fail("Expected \"player\", \"npc\" or \"middle\""));
    }
}
