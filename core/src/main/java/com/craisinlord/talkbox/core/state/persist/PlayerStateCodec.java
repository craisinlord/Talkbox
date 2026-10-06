package com.craisinlord.talkbox.core.state.persist;

import com.craisinlord.talkbox.core.state.store.NpcMemory;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import com.craisinlord.talkbox.core.state.store.StateLimits;
import com.craisinlord.talkbox.core.state.store.VisitRecord;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

public final class PlayerStateCodec {
    static final String PLAYER = "player";
    static final String VARIABLES = "variables";
    static final String NPCS = "npcs";
    static final String TIMES_TALKED = "timesTalked";
    static final String LAST_TALK = "lastTalk";
    static final String NODE_VISITS = "nodeVisits";
    static final String COUNT = "count";
    static final String LAST = "last";
    static final String SEEN = "seen";
    static final String CHOICES = "choices";
    static final String COUNTERS = "counters";

    private PlayerStateCodec() {
    }

    public static JsonObject encode(PlayerState state) {
        JsonObject json = new JsonObject();
        json.addProperty(PLAYER, state.playerId().toString());
        json.add(VARIABLES, ValueCodec.encodeVariables(state.variables()));
        json.add(NPCS, encodeNpcs(state.npcs()));
        JsonObject visits = new JsonObject();
        state.nodeVisits().forEach((key, record) -> {
            JsonObject entry = new JsonObject();
            entry.addProperty(COUNT, record.count());
            entry.addProperty(LAST, record.lastTime());
            visits.add(key, entry);
        });
        json.add(NODE_VISITS, visits);
        json.add(SEEN, encodeTimes(state.seenRefs()));
        json.add(CHOICES, encodeTimes(state.takenChoices()));
        JsonObject counters = new JsonObject();
        state.counters().forEach(counters::addProperty);
        json.add(COUNTERS, counters);
        SectionCodec.encodeInto(state.sections(), json);
        return json;
    }

    public static PlayerState decode(UUID playerId, JsonObject document, StateLimits limits, Consumer<String> issues) {
        PlayerState state = new PlayerState(playerId, limits);
        PersistJson.object(document, VARIABLES, "", issues)
                .ifPresent(json -> ValueCodec.decodeVariables(json, state.variables(), VARIABLES + ".", issues));
        PersistJson.object(document, NPCS, "", issues).ifPresent(json -> decodeNpcs(json, state, issues));
        PersistJson.object(document, NODE_VISITS, "", issues).ifPresent(json -> decodeVisits(json, state, issues));
        PersistJson.object(document, SEEN, "", issues).ifPresent(json -> decodeTimes(json, SEEN, issues, state::recordSeen));
        PersistJson.object(document, CHOICES, "", issues).ifPresent(json -> decodeTimes(json, CHOICES, issues, state::recordChoice));
        PersistJson.object(document, COUNTERS, "", issues).ifPresent(json -> {
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                OptionalLong value = PersistJson.integer(entry.getValue());
                if (value.isPresent()) {
                    state.setCounter(entry.getKey(), PersistJson.clampToInt(value.getAsLong()));
                } else {
                    issues.accept(COUNTERS + "." + entry.getKey() + " is not an integer; ignored");
                }
            }
        });
        SectionCodec.decodeInto(document, state.sections(), issues);
        state.dirty().markClean();
        return state;
    }

    private static JsonObject encodeNpcs(Map<String, NpcMemory> npcs) {
        JsonObject json = new JsonObject();
        npcs.forEach((key, memory) -> {
            if (memory.isEmpty()) {
                return;
            }
            JsonObject entry = new JsonObject();
            entry.addProperty(TIMES_TALKED, memory.timesTalked());
            memory.lastTalk().ifPresent(time -> entry.addProperty(LAST_TALK, time));
            entry.add(VARIABLES, ValueCodec.encodeVariables(memory.variables()));
            json.add(key, entry);
        });
        return json;
    }

    private static void decodeNpcs(JsonObject json, PlayerState state, Consumer<String> issues) {
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String path = NPCS + "." + entry.getKey();
            if (!entry.getValue().isJsonObject()) {
                issues.accept(path + " is not an object; ignored");
                continue;
            }
            JsonObject npcJson = entry.getValue().getAsJsonObject();
            NpcMemory memory = state.npc(entry.getKey());
            long talked = PersistJson.integer(npcJson.get(TIMES_TALKED)).orElse(0);
            memory.restore(PersistJson.clampToInt(Math.max(0, talked)), PersistJson.integer(npcJson.get(LAST_TALK)));
            PersistJson.object(npcJson, VARIABLES, path + ".", issues)
                    .ifPresent(vars -> ValueCodec.decodeVariables(vars, memory.variables(), path + "." + VARIABLES + ".", issues));
        }
    }

    private static void decodeVisits(JsonObject json, PlayerState state, Consumer<String> issues) {
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            JsonElement value = entry.getValue();
            OptionalLong count = value.isJsonObject() ? PersistJson.integer(value.getAsJsonObject().get(COUNT)) : OptionalLong.empty();
            if (count.isEmpty() || count.getAsLong() < 0) {
                issues.accept(NODE_VISITS + "." + entry.getKey() + " has no valid count; ignored");
                continue;
            }
            long last = PersistJson.integer(value.getAsJsonObject().get(LAST)).orElse(0);
            state.restoreNodeVisit(entry.getKey(), new VisitRecord(PersistJson.clampToInt(count.getAsLong()), last));
        }
    }

    private static JsonObject encodeTimes(Map<String, Long> times) {
        JsonObject json = new JsonObject();
        times.forEach(json::addProperty);
        return json;
    }

    private static void decodeTimes(JsonObject json, String field, Consumer<String> issues, BiConsumer<String, Long> sink) {
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            OptionalLong time = PersistJson.integer(entry.getValue());
            if (time.isPresent()) {
                sink.accept(entry.getKey(), time.getAsLong());
            } else {
                issues.accept(field + "." + entry.getKey() + " is not an integer game time; ignored");
            }
        }
    }
}
