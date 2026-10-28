package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.QuestState;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class QuestProgressCodec {
    public static final int SCHEMA = 2;
    public static final int LEGACY_SCHEMA = 1;
    public static final String SECTION = "quests";

    private QuestProgressCodec() {}

    public static JsonObject encode(QuestProgress progress) {
        JsonObject json = new JsonObject();
        json.addProperty("schema", SCHEMA);
        JsonObject quests = new JsonObject();
        for (Map.Entry<TbId, QuestRecord> entry : progress.records().entrySet()) {
            quests.add(entry.getKey().toString(), encodeRecord(entry.getValue()));
        }
        json.add("quests", quests);
        JsonArray tracked = new JsonArray();
        for (TbId id : progress.tracked()) {
            tracked.add(id.toString());
        }
        json.add("tracked", tracked);
        return json;
    }

    public static QuestProgress decode(JsonObject json) {
        QuestProgress progress = new QuestProgress();
        if (json == null) {
            return progress;
        }
        int schema = json.has("schema") ? json.get("schema").getAsInt() : LEGACY_SCHEMA;
        if (schema > SCHEMA) {
            throw new IllegalArgumentException("Quest progress schema " + schema + " is newer than supported (" + SCHEMA + ")");
        }
        if (json.has("quests") && json.get("quests").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("quests").entrySet()) {
                TbId id = TbId.tryParse(entry.getKey(), TbId.DEFAULT_NAMESPACE);
                if (id != null && entry.getValue().isJsonObject()) {
                    decodeRecord(entry.getValue().getAsJsonObject()).ifPresent(record -> progress.put(id, record));
                }
            }
        }
        if (json.has("tracked") && json.get("tracked").isJsonArray()) {
            for (JsonElement element : json.getAsJsonArray("tracked")) {
                TbId id = element.isJsonPrimitive() ? TbId.tryParse(element.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
                if (id != null && progress.get(id).isPresent()) {
                    progress.track(id);
                }
            }
        }
        progress.markClean();
        return progress;
    }

    public static JsonObject encodeRecord(QuestRecord record) {
        JsonObject json = new JsonObject();
        json.addProperty("state", record.state().serializedName());
        if (record.stage() != null) {
            json.addProperty("stage", record.stage());
        }
        if (!record.objectives().isEmpty()) {
            json.add("objectives", encodeCounts(record.objectives()));
        }
        json.addProperty("started", record.startedAt());
        if (record.finishedAt() >= 0) {
            json.addProperty("finished", record.finishedAt());
        }
        if (record.timesCompleted() > 0) {
            json.addProperty("times_completed", record.timesCompleted());
        }
        if (record.lastCompletedAt() >= 0) {
            json.addProperty("last_completed", record.lastCompletedAt());
        }
        if (!record.rewardChoices().isEmpty()) {
            JsonObject choices = new JsonObject();
            record.rewardChoices().forEach(choices::addProperty);
            json.add("choices", choices);
        }
        if (record.stageStartedAt() != record.startedAt()) {
            json.addProperty("stage_started", record.stageStartedAt());
        }
        if (record.startedReal() >= 0) {
            json.addProperty("started_real", record.startedReal());
        }
        if (record.stageStartedReal() >= 0 && record.stageStartedReal() != record.startedReal()) {
            json.addProperty("stage_started_real", record.stageStartedReal());
        }
        if (record.lastCompletedReal() >= 0) {
            json.addProperty("last_completed_real", record.lastCompletedReal());
        }
        if (record.lastCompletedDay() >= 0) {
            json.addProperty("last_completed_day", record.lastCompletedDay());
        }
        if (record.failReason() != null) {
            json.addProperty("fail_reason", record.failReason());
        }
        return json;
    }

    public static Optional<QuestRecord> decodeRecord(JsonObject json) {
        try {
            Optional<QuestState> state = QuestState.byName(json.get("state").getAsString());
            if (state.isEmpty() || state.get() == QuestState.NOT_STARTED) {
                return Optional.empty();
            }
            Map<String, String> choices = new LinkedHashMap<>();
            if (json.has("choices") && json.get("choices").isJsonObject()) {
                for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("choices").entrySet()) {
                    choices.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
            long started = longOr(json, "started", 0);
            long startedReal = longOr(json, "started_real", -1);
            return Optional.of(new QuestRecord(
                    state.get(),
                    json.has("stage") ? json.get("stage").getAsString() : null,
                    json.has("objectives") ? decodeCounts(json.getAsJsonObject("objectives")) : Map.of(),
                    started,
                    longOr(json, "finished", -1),
                    (int) longOr(json, "times_completed", 0),
                    longOr(json, "last_completed", -1),
                    choices,
                    longOr(json, "stage_started", started),
                    startedReal,
                    longOr(json, "stage_started_real", startedReal),
                    longOr(json, "last_completed_real", -1),
                    longOr(json, "last_completed_day", -1),
                    json.has("fail_reason") ? json.get("fail_reason").getAsString() : null));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    static JsonObject encodeCounts(Map<String, Integer> counts) {
        JsonObject json = new JsonObject();
        counts.forEach(json::addProperty);
        return json;
    }

    static Map<String, Integer> decodeCounts(JsonObject json) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isNumber()) {
                counts.put(entry.getKey(), entry.getValue().getAsInt());
            }
        }
        return counts;
    }

    private static long longOr(JsonObject json, String key, long fallback) {
        return json.has(key) ? json.get(key).getAsLong() : fallback;
    }
}
