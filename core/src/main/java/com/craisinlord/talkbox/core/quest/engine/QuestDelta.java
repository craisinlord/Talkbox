package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.QuestState;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record QuestDelta(
        TbId quest,
        QuestState state,
        String stage,
        Map<String, Integer> objectives,
        boolean tracked,
        int timesCompleted,
        long startedAt) {
    public QuestDelta {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(state, "state");
        objectives = objectives == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(objectives));
    }

    public static QuestDelta of(TbId quest, QuestRecord record, boolean tracked) {
        if (record == null) {
            return removed(quest);
        }
        return new QuestDelta(quest, record.state(), record.stage(), record.objectives(), tracked, record.timesCompleted(), record.startedAt());
    }

    public static QuestDelta removed(TbId quest) {
        return new QuestDelta(quest, QuestState.NOT_STARTED, null, Map.of(), false, 0, -1);
    }

    public boolean isRemoval() {
        return state == QuestState.NOT_STARTED;
    }

    public void applyTo(QuestProgress progress) {
        if (isRemoval()) {
            progress.remove(quest);
            return;
        }
        QuestRecord previous = progress.get(quest).orElse(null);
        long finished = previous == null ? -1 : previous.finishedAt();
        long last = previous == null ? -1 : previous.lastCompletedAt();
        Map<String, String> choices = previous == null ? Map.of() : previous.rewardChoices();
        progress.put(quest, new QuestRecord(state, stage, objectives, startedAt, finished, timesCompleted, last, choices));
        if (tracked) {
            progress.track(quest);
        } else {
            progress.untrack(quest);
        }
    }

    public JsonObject toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("quest", quest.toString());
        json.addProperty("state", state.serializedName());
        if (stage != null) {
            json.addProperty("stage", stage);
        }
        json.add("objectives", QuestProgressCodec.encodeCounts(objectives));
        json.addProperty("tracked", tracked);
        json.addProperty("times_completed", timesCompleted);
        json.addProperty("started", startedAt);
        return json;
    }

    public static QuestDelta fromJson(JsonObject json) {
        TbId quest = TbId.parse(json.get("quest").getAsString());
        QuestState state = QuestState.byName(json.get("state").getAsString())
                .orElseThrow(() -> new IllegalArgumentException("Unknown quest state " + json.get("state")));
        return new QuestDelta(
                quest,
                state,
                json.has("stage") ? json.get("stage").getAsString() : null,
                json.has("objectives") ? QuestProgressCodec.decodeCounts(json.getAsJsonObject("objectives")) : Map.of(),
                json.has("tracked") && json.get("tracked").getAsBoolean(),
                json.has("times_completed") ? json.get("times_completed").getAsInt() : 0,
                json.has("started") ? json.get("started").getAsLong() : -1);
    }
}
