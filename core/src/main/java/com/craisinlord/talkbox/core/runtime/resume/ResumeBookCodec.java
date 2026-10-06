package com.craisinlord.talkbox.core.runtime.resume;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.persist.MigrationChain;
import com.craisinlord.talkbox.core.state.persist.ValueCodec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ResumeBookCodec {
    public static final MigrationChain MIGRATIONS = MigrationChain.initial();
    static final String SCHEMA = "schema";
    static final String POINTS = "points";
    private static final String NPC = "npc";
    private static final String START = "start";
    private static final String OWNER = "owner";
    private static final String AT = "at";
    private static final String CALLS = "calls";
    private static final String VARIABLES = "vars";
    private static final String SAVED = "t";
    private static final String REASON = "reason";
    private static final String DIALOGUE = "dialogue";
    private static final String NODE = "node";
    private static final String PHASE = "phase";
    private static final String LINE = "line";
    private static final String LINE_ACTIONS = "la";
    private static final String NODE_ACTIONS = "na";
    private static final String CHOICE = "choice";
    private static final String CHOICE_ACTIONS = "ca";
    private static final String LINE_CUES = "lc";
    private static final String RAN_CUES = "rc";
    private static final String THEN = "then";

    private ResumeBookCodec() {}

    public static ResumeBook decode(JsonObject json) {
        JsonElement schema = json.get(SCHEMA);
        int version = schema == null ? 1 : schema.getAsInt();
        JsonObject current = MIGRATIONS.upgrade(json, version);
        ResumeBook book = new ResumeBook();
        if (current.get(POINTS) instanceof JsonArray points) {
            for (JsonElement element : points) {
                point(element).ifPresent(book::save);
            }
        }
        return book;
    }

    public static JsonObject encode(ResumeBook book) {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA, MIGRATIONS.currentVersion());
        JsonArray points = new JsonArray();
        book.points().forEach(point -> points.add(encode(point)));
        json.add(POINTS, points);
        return json;
    }

    private static JsonObject encode(ResumePoint point) {
        JsonObject json = new JsonObject();
        if (point.npc() != null) {
            json.addProperty(NPC, point.npc().toString());
        }
        json.addProperty(START, point.start().toString());
        json.addProperty(OWNER, point.owner().toString());
        json.add(AT, encode(point.position()));
        if (!point.calls().isEmpty()) {
            JsonArray calls = new JsonArray();
            for (ResumePoint.Call call : point.calls()) {
                JsonObject entry = new JsonObject();
                entry.addProperty(DIALOGUE, call.dialogue().toString());
                if (call.then() != null) {
                    entry.addProperty(THEN, call.then().toString());
                }
                calls.add(entry);
            }
            json.add(CALLS, calls);
        }
        if (!point.variables().isEmpty()) {
            JsonObject variables = new JsonObject();
            point.variables().forEach((name, value) -> variables.add(name, ValueCodec.encode(value)));
            json.add(VARIABLES, variables);
        }
        json.addProperty(SAVED, point.savedAt());
        json.addProperty(REASON, point.reason());
        return json;
    }

    private static JsonObject encode(ResumePosition position) {
        JsonObject json = new JsonObject();
        json.addProperty(DIALOGUE, position.dialogue().toString());
        json.addProperty(NODE, position.node());
        json.addProperty(PHASE, position.phase().name().toLowerCase(Locale.ROOT));
        if (position.line() != null) {
            json.addProperty(LINE, position.line());
        }
        count(json, LINE_ACTIONS, position.lineActions());
        count(json, NODE_ACTIONS, position.nodeActions());
        if (position.choice() != null) {
            json.addProperty(CHOICE, position.choice());
        }
        count(json, CHOICE_ACTIONS, position.choiceActions());
        count(json, LINE_CUES, position.lineCues());
        if (!position.ranCues().isEmpty()) {
            JsonArray ran = new JsonArray();
            position.ranCues().forEach(ran::add);
            json.add(RAN_CUES, ran);
        }
        return json;
    }

    private static Optional<ResumePoint> point(JsonElement element) {
        try {
            JsonObject json = element.getAsJsonObject();
            List<ResumePoint.Call> calls = new ArrayList<>();
            if (json.get(CALLS) instanceof JsonArray array) {
                for (JsonElement call : array) {
                    calls.add(call(call.getAsJsonObject()));
                }
            }
            Map<String, Value> variables = new LinkedHashMap<>();
            if (json.get(VARIABLES) instanceof JsonObject values) {
                values.entrySet().forEach(entry -> ValueCodec.decode(entry.getValue()).ifPresent(value -> variables.put(entry.getKey(), value)));
            }
            return Optional.of(new ResumePoint(json.has(NPC) ? id(json, NPC) : null, id(json, START), id(json, OWNER),
                    position(json.getAsJsonObject(AT)), calls, variables, json.has(SAVED) ? json.get(SAVED).getAsLong() : 0, text(json, REASON)));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static ResumePoint.Call call(JsonObject json) {
        TbId dialogue = id(json, DIALOGUE);
        String then = text(json, THEN);
        return new ResumePoint.Call(dialogue, then == null ? null : Target.parse(then, dialogue.namespace()));
    }

    private static ResumePosition position(JsonObject json) {
        return new ResumePosition(id(json, DIALOGUE), json.get(NODE).getAsString(),
                ResumePosition.Phase.valueOf(json.get(PHASE).getAsString().toUpperCase(Locale.ROOT)), text(json, LINE), count(json, LINE_ACTIONS),
                count(json, NODE_ACTIONS), text(json, CHOICE), count(json, CHOICE_ACTIONS), count(json, LINE_CUES), ranCues(json));
    }

    private static List<String> ranCues(JsonObject json) {
        List<String> ran = new ArrayList<>();
        if (json.get(RAN_CUES) instanceof JsonArray array) {
            array.forEach(cue -> ran.add(cue.getAsString()));
        }
        return ran;
    }

    private static TbId id(JsonObject json, String key) {
        return TbId.parse(json.get(key).getAsString());
    }

    private static String text(JsonObject json, String key) {
        return json.get(key) instanceof JsonPrimitive primitive ? primitive.getAsString() : null;
    }

    private static int count(JsonObject json, String key) {
        return json.get(key) instanceof JsonPrimitive primitive ? primitive.getAsInt() : 0;
    }

    private static void count(JsonObject json, String key, int value) {
        if (value > 0) {
            json.addProperty(key, value);
        }
    }
}
