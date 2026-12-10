package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

enum StepType {
    CAMERA_KEY(StepParsers::cameraKey, "position", "shot", "of", "with", "side", "zoom", "distance", "height", "look_at", "yaw", "pitch", "fov", "roll",
            "duration", "easing", "path"),
    CAMERA_ORBIT(StepParsers::cameraOrbit, "around", "radius", "from", "to", "height", "look_at", "fov", "duration", "easing"),
    CAMERA_RELEASE(StepParsers::cameraRelease),
    FADE(StepParsers::fade, "color", "from", "to", "duration", "easing"),
    FLASH(StepParsers::flash, "color", "duration"),
    SHAKE(StepParsers::shake, "amplitude", "duration"),
    TITLE(StepParsers::title, "title", "subtitle", "fade_in", "hold", "fade_out"),
    LETTERBOX(StepParsers::letterbox, "enabled", "size", "duration"),
    LINE(StepParsers::line, "speaker", "text", "display", "duration", "wait_for_input", "timeout"),
    NPC_MOVE(StepParsers::npcMove, "npc", "to", "speed", "wait", "timeout"),
    NPC_LOOK(StepParsers::npcLook, "npc", "target"),
    NPC_GESTURE(StepParsers::npcGesture, "npc", "gesture", "duration"),
    NPC_EMOTE(StepParsers::npcEmote, "npc", "emote", "duration"),
    NPC_POSE(StepParsers::npcPose, "npc", "pose"),
    NPC_MOUNT(StepParsers::npcMount, "npc", "mount"),
    NPC_DISMOUNT(StepParsers::npcDismount, "npc", "remove_mount"),
    NPC_FLY(StepParsers::npcFly, "npc", "to", "speed", "land", "wait", "timeout"),
    NPC_CIRCLE(StepParsers::npcCircle, "npc", "around", "radius", "height", "duration", "speed"),
    NPC_CAST(StepParsers::npcCast, "npc", "spell", "glyphs", "level", "target", "cosmetic"),
    NPC_BOARD(StepParsers::npcBoard, "npc", "near", "radius"),
    NPC_PILOT(StepParsers::npcPilot, "npc", "to", "ship", "speed", "assist", "altitude", "land", "wait", "timeout"),
    SHIP_ASSEMBLE(StepParsers::shipAssemble, "piece", "ship"),
    DIALOGUE(StepParsers::dialogue, "dialogue", "node", "speaker"),
    PARTICLES(StepParsers::particles, "particle", "position", "count", "spread", "speed"),
    SOUND(StepParsers::sound, "sound", "position", "volume", "pitch"),
    MUSIC(StepParsers::music, "mode", "track", "fade", "volume"),
    RUN_ACTIONS(StepParsers::runActions, "actions", "on_skip"),
    WAIT(StepParsers::waitStep, "seconds", "until", "timeout"),
    WAIT_FOR_TRACKS(StepParsers::waitForTracks, "tracks");

    static final List<String> KEYS = Arrays.stream(values()).map(StepType::key).toList();

    interface Parser {
        StepAction parse(JsonFields fields, LogicReader logic) throws ContentException;
    }

    private final Parser parser;
    private final String[] known;

    StepType(Parser parser, String... fields) {
        this.parser = parser;
        this.known = Stream.concat(Stream.of("type", "at", "async"), Arrays.stream(fields)).toArray(String[]::new);
    }

    String key() {
        return SequenceEnums.key(this);
    }

    JsonFields fields(JsonObject json, ParseContext ctx) throws ContentException {
        return JsonFields.of(json, ctx, known);
    }

    StepAction parse(JsonFields fields, LogicReader logic) throws ContentException {
        return parser.parse(fields, logic);
    }

    static Optional<StepType> byKey(String key) {
        return Arrays.stream(values()).filter(type -> type.key().equals(key)).findFirst();
    }
}
