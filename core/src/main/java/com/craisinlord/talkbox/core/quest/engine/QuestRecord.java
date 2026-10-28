package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.Repeatability;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record QuestRecord(
        QuestState state,
        String stage,
        Map<String, Integer> objectives,
        long startedAt,
        long finishedAt,
        int timesCompleted,
        long lastCompletedAt,
        Map<String, String> rewardChoices,
        long stageStartedAt,
        long startedReal,
        long stageStartedReal,
        long lastCompletedReal,
        long lastCompletedDay,
        String failReason) {
    public QuestRecord {
        Objects.requireNonNull(state, "state");
        objectives = objectives == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(objectives));
        rewardChoices = rewardChoices == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(rewardChoices));
        timesCompleted = Math.max(0, timesCompleted);
        failReason = failReason == null || failReason.isEmpty() ? null : failReason;
    }

    public QuestRecord(QuestState state, String stage, Map<String, Integer> objectives, long startedAt, long finishedAt, int timesCompleted,
            long lastCompletedAt, Map<String, String> rewardChoices) {
        this(state, stage, objectives, startedAt, finishedAt, timesCompleted, lastCompletedAt, rewardChoices, startedAt, -1, -1, -1, -1, null);
    }

    public static QuestRecord started(String stage, long now, QuestRecord previous) {
        return started(stage, now, -1, previous);
    }

    public static QuestRecord started(String stage, long now, long nowReal, QuestRecord previous) {
        int times = previous == null ? 0 : previous.timesCompleted;
        long last = previous == null ? -1 : previous.lastCompletedAt;
        long lastReal = previous == null ? -1 : previous.lastCompletedReal;
        long lastDay = previous == null ? -1 : previous.lastCompletedDay;
        return new QuestRecord(QuestState.ACTIVE, stage, Map.of(), now, -1, times, last, Map.of(), now, nowReal, nowReal, lastReal, lastDay,
                null);
    }

    public int objective(String key) {
        return objectives.getOrDefault(key, 0);
    }

    public Repeatability.Completion lastCompletion() {
        return new Repeatability.Completion(lastCompletedAt, lastCompletedReal, lastCompletedDay);
    }

    public boolean isOpen() {
        return state == QuestState.ACTIVE || state == QuestState.COMPLETED;
    }

    public QuestRecord withObjective(String key, int value) {
        Map<String, Integer> next = new LinkedHashMap<>(objectives);
        if (value <= 0) {
            next.remove(key);
        } else {
            next.put(key, value);
        }
        return new QuestRecord(state, stage, next, startedAt, finishedAt, timesCompleted, lastCompletedAt, rewardChoices, stageStartedAt,
                startedReal, stageStartedReal, lastCompletedReal, lastCompletedDay, failReason);
    }

    public QuestRecord enterStage(String nextStage, Collection<String> resetObjectives) {
        return enterStage(nextStage, resetObjectives, stageStartedAt, stageStartedReal);
    }

    public QuestRecord enterStage(String nextStage, Collection<String> resetObjectives, long now, long nowReal) {
        Map<String, Integer> next = new LinkedHashMap<>(objectives);
        next.keySet().removeAll(resetObjectives);
        return new QuestRecord(QuestState.ACTIVE, nextStage, next, startedAt, -1, timesCompleted, lastCompletedAt, rewardChoices, now,
                startedReal, nowReal, lastCompletedReal, lastCompletedDay, null);
    }

    public QuestRecord finish(QuestState finalState, long now) {
        return finish(finalState, now, null);
    }

    public QuestRecord finish(QuestState finalState, long now, String reason) {
        return new QuestRecord(finalState, stage, objectives, startedAt, now, timesCompleted, lastCompletedAt, rewardChoices, stageStartedAt,
                startedReal, stageStartedReal, lastCompletedReal, lastCompletedDay, reason);
    }

    public QuestRecord turnedIn(long now) {
        return turnedIn(now, -1, -1);
    }

    public QuestRecord turnedIn(long now, long nowReal, long day) {
        return new QuestRecord(QuestState.TURNED_IN, stage, objectives, startedAt, now, timesCompleted + 1, now, rewardChoices, stageStartedAt,
                startedReal, stageStartedReal, nowReal, day, null);
    }

    public QuestRecord restoredAfterAbandon() {
        return new QuestRecord(QuestState.TURNED_IN, null, Map.of(), startedAt, lastCompletedAt, timesCompleted, lastCompletedAt, Map.of(),
                startedAt, startedReal, startedReal, lastCompletedReal, lastCompletedDay, null);
    }

    public QuestRecord withRealStart(long nowReal) {
        long quest = startedReal >= 0 ? startedReal : nowReal;
        long stageReal = stageStartedReal >= 0 ? stageStartedReal : nowReal;
        return new QuestRecord(state, stage, objectives, startedAt, finishedAt, timesCompleted, lastCompletedAt, rewardChoices, stageStartedAt,
                quest, stageReal, lastCompletedReal, lastCompletedDay, failReason);
    }

    public QuestRecord withChoice(String group, String option) {
        Map<String, String> next = new LinkedHashMap<>(rewardChoices);
        next.put(group, option);
        return new QuestRecord(state, stage, objectives, startedAt, finishedAt, timesCompleted, lastCompletedAt, next, stageStartedAt,
                startedReal, stageStartedReal, lastCompletedReal, lastCompletedDay, failReason);
    }
}
