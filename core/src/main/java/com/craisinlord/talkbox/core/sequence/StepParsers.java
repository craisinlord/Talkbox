package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.ability.load.AbilityParser;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.client.camera.CameraStyleParser;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.load.lint.MisplacedCues;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.load.parse.TextParsing;
import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.MarkupResult;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.CameraPath;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.LineDisplay;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.MusicMode;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;

final class StepParsers {
    private StepParsers() {}

    static StepAction cameraKey(JsonFields f, LogicReader logic) throws ContentException {
        StepAction.Shot shot = shot(f);
        return new StepAction.CameraKey(shot == null ? SequenceParser.anchor(f.require("position"), f.at("position"), false) : null, shot,
                f.has("look_at") ? SequenceParser.anchor(f.get("look_at"), f.at("look_at"), true) : null,
                optBoxed(f, "yaw"), optBoxed(f, "pitch"), optBoxed(f, "fov"),
                f.has("roll") ? Double.valueOf(CameraStyleParser.number(f, "roll", 0, -Cue.MAX_ROLL, Cue.MAX_ROLL)) : null,
                f.optDouble("duration", 0), easing(f, Easing.EASE_IN_OUT), path(f));
    }

    static StepAction cameraOrbit(JsonFields f, LogicReader logic) throws ContentException {
        Anchor around = SequenceParser.anchor(f.require("around"), f.at("around"), false);
        double[] radius = pair(f, "radius", 8);
        double[] height = pair(f, "height", 0);
        return new StepAction.CameraOrbit(around, radius[0], radius[1], f.optDouble("from", 0), f.optDouble("to", 360), height[0], height[1],
                f.has("look_at") ? SequenceParser.anchor(f.get("look_at"), f.at("look_at"), true) : null, optBoxed(f, "fov"),
                f.optDouble("duration", 8), easing(f, Easing.EASE_IN_OUT));
    }

    private static double[] pair(JsonFields f, String field, double fallback) throws ContentException {
        if (!f.has(field)) {
            return new double[] {fallback, fallback};
        }
        JsonElement value = f.get(field);
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            if (array.size() != 2) {
                throw f.at(field).fail("Expected a number or [first, second]");
            }
            return new double[] {JsonFields.asNumber(array.get(0), f.at(field).at(0)), JsonFields.asNumber(array.get(1), f.at(field).at(1))};
        }
        double single = JsonFields.asNumber(value, f.at(field));
        return new double[] {single, single};
    }

    static StepAction cameraRelease(JsonFields f, LogicReader logic) {
        return new StepAction.CameraRelease();
    }

    static StepAction fade(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Fade(color(f, "color", 0xFF000000), optBoxed(f, "from"), f.optDouble("to", 1), f.optDouble("duration", 1),
                easing(f, Easing.LINEAR));
    }

    static StepAction flash(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Flash(color(f, "color", 0xFFFFFFFF), f.optDouble("duration", 0.3));
    }

    static StepAction shake(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Shake(f.optDouble("amplitude", 1), f.optDouble("duration", 0.5));
    }

    static StepAction title(JsonFields f, LogicReader logic) throws ContentException {
        TextSource title = text(f.require("title"), f.at("title"));
        TextSource subtitle = f.has("subtitle") ? text(f.get("subtitle"), f.at("subtitle")) : TextSource.EMPTY;
        return new StepAction.Title(title, subtitle, f.optDouble("fade_in", 0.5), f.optDouble("hold", 2), f.optDouble("fade_out", 0.5));
    }

    static StepAction letterbox(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Letterbox(f.optBool("enabled", true), f.optDouble("size", SequenceDefinition.DEFAULT_LETTERBOX_SIZE),
                f.optDouble("duration", 0.5));
    }

    static StepAction line(JsonFields f, LogicReader logic) throws ContentException {
        TbId speaker = f.has("speaker") ? f.requireId("speaker") : SequenceParser.NARRATOR;
        TextSource source = text(f.require("text"), f.at("text"));
        String text = SequenceParser.written(source);
        if (MisplacedCues.in(text)) {
            f.at("text").warn(MisplacedCues.MESSAGE);
        }
        LineDisplay display = SequenceEnums.byKey(LineDisplay.class, f.optString("display", "subtitle"))
                .orElseThrow(() -> f.at("display").fail("Expected \"subtitle\" or \"box\""));
        double duration = f.has("duration") ? f.optDouble("duration", 0) : SequenceParser.autoDuration(text, source.localized().key());
        return new StepAction.Line(speaker, source, display, duration, f.optBool("wait_for_input", false), f.optDouble("timeout", 0));
    }

    static StepAction npcMove(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.NpcMove(participant(f), SequenceParser.anchor(f.require("to"), f.at("to"), false), f.optDouble("speed", 1),
                f.optBool("wait", true), f.optDouble("timeout", 10));
    }

    static StepAction npcLook(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.NpcLook(participant(f), SequenceParser.anchor(f.require("target"), f.at("target"), true));
    }

    static StepAction npcGesture(JsonFields f, LogicReader logic) throws ContentException {
        StepAction action = new StepAction.NpcGesture(participant(f), f.requireString("gesture").trim(), f.optDouble("duration", 0));
        GestureCatalog.problem(f.requireString("gesture").trim()).ifPresent(f.at("gesture")::warn);
        return action;
    }

    static StepAction npcEmote(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.NpcEmote(participant(f), f.requireString("emote").trim(), f.optDouble("duration", 2));
    }

    static StepAction dialogue(JsonFields f, LogicReader logic) throws ContentException {
        String node = f.optString("node", null);
        String speaker = f.has("speaker") ? SequenceParser.participant(f.require("speaker"), f.at("speaker")) : null;
        return new StepAction.Dialogue(f.requireId("dialogue"), node == null || node.isBlank() ? null : node.trim(), speaker);
    }

    static StepAction npcPose(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.NpcPose(participant(f), ScenePose.read(f, "pose"));
    }

    static StepAction npcMount(JsonFields f, LogicReader logic) throws ContentException {
        MountSpec mount = f.has("mount") ? AbilityParser.mount(f.get("mount"), f.at("mount")) : null;
        return new StepAction.NpcMount(participant(f), mount);
    }

    static StepAction npcDismount(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.NpcDismount(participant(f), f.optBool("remove_mount", false));
    }

    static StepAction npcFly(JsonFields f, LogicReader logic) throws ContentException {
        double speed = f.optDouble("speed", 1);
        if (!(speed > 0) || speed > 4) {
            throw f.at("speed").fail("\"speed\" must be greater than 0 and at most 4");
        }
        return new StepAction.NpcFly(participant(f), SequenceParser.anchor(f.require("to"), f.at("to"), false), speed, f.optBool("land", false),
                f.optBool("wait", true), f.optDouble("timeout", 30));
    }

    static StepAction npcCircle(JsonFields f, LogicReader logic) throws ContentException {
        double radius = f.optDouble("radius", 12);
        if (!(radius >= 2) || radius > 128) {
            throw f.at("radius").fail("\"radius\" must be between 2 and 128");
        }
        double seconds = f.optDouble("duration", 10);
        if (!(seconds > 0)) {
            throw f.at("duration").fail("\"duration\" must be greater than 0");
        }
        double speed = f.optDouble("speed", 1);
        if (!(speed > 0) || speed > 4) {
            throw f.at("speed").fail("\"speed\" must be greater than 0 and at most 4");
        }
        return new StepAction.NpcCircle(participant(f), SequenceParser.anchor(f.require("around"), f.at("around"), false), radius,
                f.optDouble("height", 12), seconds, speed);
    }

    static StepAction npcCast(JsonFields f, LogicReader logic) throws ContentException {
        SpellCast cast = AbilityParser.cast(f);
        Anchor target = f.has("target") ? SequenceParser.anchor(f.get("target"), f.at("target"), true) : Anchor.player(new Vec3(0, Anchor.EYE_HEIGHT, 0));
        return new StepAction.NpcCast(participant(f), cast, target, f.optBool("cosmetic", false));
    }

    static StepAction npcBoard(JsonFields f, LogicReader logic) throws ContentException {
        double radius = f.optDouble("radius", 6);
        if (!(radius > 0) || radius > 32) {
            throw f.at("radius").fail("\"radius\" must be greater than 0 and at most 32");
        }
        return new StepAction.NpcBoard(participant(f), SequenceParser.anchor(f.require("near"), f.at("near"), false), radius);
    }

    static StepAction shipAssemble(JsonFields f, LogicReader logic) throws ContentException {
        String ship = f.requireString("ship").trim();
        if (ship.isEmpty()) {
            throw f.at("ship").fail("\"ship\" needs a ship name");
        }
        String piece = f.has("piece") ? f.requireString("piece").trim() : null;
        if (piece != null) {
            try {
                PieceMatcher.parse(piece);
            } catch (IllegalArgumentException e) {
                throw f.at("piece").fail("Invalid piece: " + e.getMessage() + " (use a template id or a prefix ending in *)");
            }
        }
        return new StepAction.ShipAssemble(piece == null || piece.isEmpty() ? null : piece, ship);
    }

    static StepAction npcPilot(JsonFields f, LogicReader logic) throws ContentException {
        double timeout = f.optDouble("timeout", 60);
        if (!(timeout > 0)) {
            throw f.at("timeout").fail("\"timeout\" must be greater than 0");
        }
        PilotOrder order = PilotOrder.parse(f, f.has("ship") ? f.requireString("ship") : null);
        return new StepAction.NpcPilot(participant(f), SequenceParser.anchor(f.require("to"), f.at("to"), false), order, f.optBool("wait", true),
                timeout);
    }

    static StepAction particles(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Particles(f.requireId("particle"), SequenceParser.anchor(f.require("position"), f.at("position"), false),
                f.has("count") ? JsonFields.asInt(f.get("count"), 1, f.at("count")) : 1,
                f.has("spread") ? SequenceParser.vec(f.get("spread"), f.at("spread")) : Vec3.ZERO, f.optDouble("speed", 0));
    }

    static StepAction sound(JsonFields f, LogicReader logic) throws ContentException {
        return new StepAction.Sound(f.requireId("sound"),
                f.has("position") ? SequenceParser.anchor(f.get("position"), f.at("position"), false) : null,
                (float) f.optDouble("volume", 1), (float) f.optDouble("pitch", 1));
    }

    static StepAction music(JsonFields f, LogicReader logic) throws ContentException {
        MusicMode mode = SequenceEnums.byKey(MusicMode.class, f.optString("mode", "play"))
                .orElseThrow(() -> f.at("mode").fail("Expected play, stop or fade"));
        TbId track = f.optId("track");
        if (mode == MusicMode.PLAY && track == null) {
            throw JsonFields.missing("track", f.ctx());
        }
        return new StepAction.Music(mode, track, f.optDouble("fade", 0), (float) f.optDouble("volume", 1));
    }

    static StepAction runActions(JsonFields f, LogicReader logic) throws ContentException {
        String onSkip = f.optString("on_skip", "run");
        if (!onSkip.equals("run") && !onSkip.equals("skip")) {
            throw f.at("on_skip").fail("Expected \"run\" or \"skip\"");
        }
        return new StepAction.RunActions(logic.actions(f.require("actions"), f.at("actions")), onSkip.equals("run"));
    }

    static StepAction waitStep(JsonFields f, LogicReader logic) throws ContentException {
        TbId until = f.optId("until");
        if (until == null && !f.has("seconds")) {
            throw f.ctx().fail("A wait needs \"seconds\" or \"until\"");
        }
        return new StepAction.Wait(f.optDouble("seconds", 0), until, f.optDouble("timeout", 0));
    }

    static StepAction waitForTracks(JsonFields f, LogicReader logic) throws ContentException {
        List<String> names = new ArrayList<>();
        if (f.has("tracks")) {
            JsonElement value = f.get("tracks");
            if (value.isJsonArray()) {
                JsonArray array = value.getAsJsonArray();
                for (int i = 0; i < array.size(); i++) {
                    names.add(JsonFields.asToken(array.get(i), f.at("tracks").at(i)));
                }
            } else {
                names.add(JsonFields.asToken(value, f.at("tracks")));
            }
        }
        return new StepAction.WaitForTracks(names);
    }

    private static StepAction.Shot shot(JsonFields f) throws ContentException {
        if (!f.has("shot")) {
            for (String key : List.of("of", "with", "side", "zoom", "distance", "height")) {
                if (f.has(key)) {
                    throw f.at(key).fail("Only works together with \"shot\"");
                }
            }
            return null;
        }
        for (String key : List.of("position", "look_at", "yaw", "pitch")) {
            if (f.has(key)) {
                throw f.at(key).fail("Cannot be combined with \"shot\"");
            }
        }
        TbId preset = JsonFields.parseId(f.optString("shot"), TbId.DEFAULT_NAMESPACE, f.at("shot"));
        if (CameraPresets.NONE.equals(preset) || CameraPresets.DEFAULT.equals(preset)) {
            throw f.at("shot").fail("'" + preset + "' is not a shot; it leaves the camera at the player's eyes");
        }
        String problem = CameraPresets.unknownProblem(preset);
        if (problem != null) {
            throw f.at("shot").fail(problem);
        }
        Anchor of = SequenceParser.anchor(f.require("of"), f.at("of"), true);
        Anchor with = f.has("with") ? SequenceParser.anchor(f.get("with"), f.at("with"), true) : Anchor.player(new Vec3(0, Anchor.EYE_HEIGHT, 0));
        if (of.equals(with)) {
            throw f.at(f.has("with") ? "with" : "of").fail("\"of\" and \"with\" must differ (\"with\" is the player unless given)");
        }
        CameraTune tune = new CameraTune(CameraStyleParser.side(f), CameraStyleParser.number(f, "zoom", 1, CameraTune.MIN_ZOOM, CameraTune.MAX_ZOOM),
                CameraStyleParser.number(f, "distance", 1, CameraTune.MIN_DISTANCE, CameraTune.MAX_DISTANCE),
                CameraStyleParser.number(f, "height", 0, -CameraTune.MAX_HEIGHT, CameraTune.MAX_HEIGHT), 0f);
        return new StepAction.Shot(preset, of, with, tune);
    }

    private static TextSource text(JsonElement json, ParseContext ctx) throws ContentException {
        TextSource source = TextParsing.text(json, ctx);
        markup(SequenceParser.written(source), ctx);
        return source;
    }

    private static void markup(String text, ParseContext ctx) {
        if (text == null || text.isEmpty() || ctx.problems() == null) {
            return;
        }
        MarkupResult result = MarkupParser.strict().parse(text);
        for (MarkupDiagnostic d : result.diagnostics()) {
            String message = "Markup column " + d.column() + ": " + d.message();
            if (d.isError()) {
                ctx.error(message);
            } else {
                ctx.warn(message);
            }
        }
    }

    private static String participant(JsonFields f) throws ContentException {
        return SequenceParser.participant(f.require("npc"), f.at("npc"));
    }

    private static Double optBoxed(JsonFields f, String key) throws ContentException {
        return f.has(key) ? JsonFields.asNumber(f.get(key), f.at(key)) : null;
    }

    private static Easing easing(JsonFields f, Easing fallback) throws ContentException {
        if (!f.has("easing")) {
            return fallback;
        }
        String key = f.optString("easing");
        return Easing.byKey(key).orElseThrow(() -> f.at("easing").fail("Unknown easing '" + key + "' (linear, ease_in, ease_out, ease_in_out, smooth)"));
    }

    private static CameraPath path(JsonFields f) throws ContentException {
        String key = f.optString("path", "spline");
        return SequenceEnums.byKey(CameraPath.class, key).orElseThrow(() -> f.at("path").fail("Expected \"spline\" or \"linear\""));
    }

    private static int color(JsonFields f, String key, int fallback) throws ContentException {
        if (!f.has(key)) {
            return fallback;
        }
        return SequenceParser.parseColor(f.get(key), f.at(key));
    }
}
