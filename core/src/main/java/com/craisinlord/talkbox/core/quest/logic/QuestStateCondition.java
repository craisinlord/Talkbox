package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.QuestView;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record QuestStateCondition(TbId quest, Set<QuestState> states, String stage, String objective, Integer min, Integer minCompletions,
        Integer maxCompletions, String reason) implements Condition {
    public QuestStateCondition {
        Objects.requireNonNull(quest, "quest");
        states = states == null || states.isEmpty() ? Set.of() : Set.copyOf(states);
    }

    public QuestStateCondition(TbId quest, Set<QuestState> states, String stage, String objective, Integer min) {
        this(quest, states, stage, objective, min, null, null, null);
    }

    public static final List<String> FAIL_REASONS = List.of("time_limit", "condition", "requested");

    public static QuestStateCondition parse(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject json = JsonFields.object(element, ctx);
        TbId quest = JsonFields.requireId(json, "quest", ctx.defaultNamespace(), ctx);
        Set<QuestState> states = parseStates(json.get("state"), ctx.at("state"));
        String stage = JsonFields.optString(json, "stage", null, ctx);
        String objective = JsonFields.optString(json, "objective", null, ctx);
        Integer min = json.has("min") ? JsonFields.optInt(json, "min", 0, ctx) : null;
        if (min != null && objective == null) {
            throw ctx.at("min").fail("\"min\" needs an \"objective\"");
        }
        Integer minCompletions = json.has("min_completions") ? JsonFields.optInt(json, "min_completions", 0, 0, ctx) : null;
        Integer maxCompletions = json.has("max_completions") ? JsonFields.optInt(json, "max_completions", 0, 0, ctx) : null;
        String reason = JsonFields.optToken(json, "reason", null, ctx);
        if (reason != null && !FAIL_REASONS.contains(reason)) {
            throw ctx.at("reason").fail("Unknown failure reason '" + reason + "' (" + String.join(", ", FAIL_REASONS) + ")");
        }
        if (reason != null && states.isEmpty()) {
            states = EnumSet.of(QuestState.FAILED);
        }
        if (states.isEmpty() && stage == null && objective == null && minCompletions == null && maxCompletions == null) {
            states = EnumSet.of(QuestState.ACTIVE);
        }
        return new QuestStateCondition(quest, states, stage, objective, min, minCompletions, maxCompletions, reason);
    }

    private static Set<QuestState> parseStates(JsonElement element, ParseContext ctx) throws ContentException {
        Set<QuestState> states = EnumSet.noneOf(QuestState.class);
        if (element == null || element.isJsonNull()) {
            return states;
        }
        if (JsonFields.isString(element)) {
            states.add(state(element.getAsString(), ctx));
            return states;
        }
        if (!element.isJsonArray()) {
            throw ctx.fail("Expected a quest state or a list of states");
        }
        JsonArray array = element.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            if (!JsonFields.isString(array.get(i))) {
                throw ctx.at(i).fail("Expected a quest state");
            }
            states.add(state(array.get(i).getAsString(), ctx.at(i)));
        }
        return states;
    }

    private static QuestState state(String name, ParseContext ctx) throws ContentException {
        Optional<QuestState> state = QuestState.byName(name);
        if (state.isEmpty()) {
            throw ctx.fail("Unknown quest state '" + name + "' (" + Arrays.toString(Arrays.stream(QuestState.values()).map(QuestState::serializedName).toArray()) + ")");
        }
        return state.get();
    }

    @Override
    public boolean test(EvalContext ctx) {
        QuestView view = ctx.quests();
        if (!states.isEmpty() && !states.contains(view.state(quest))) {
            return false;
        }
        if (stage != null && !view.currentStage(quest).filter(stage::equals).isPresent()) {
            return false;
        }
        if (minCompletions != null && view.timesCompleted(quest) < minCompletions) {
            return false;
        }
        if (maxCompletions != null && view.timesCompleted(quest) > maxCompletions) {
            return false;
        }
        if (reason != null && !view.failReason(quest).filter(reason::equals).isPresent()) {
            return false;
        }
        if (objective != null) {
            return min == null ? view.objectiveComplete(quest, objective) : view.objectiveProgress(quest, objective) >= min;
        }
        return true;
    }

    @Override
    public int specificity() {
        return 1 + (stage != null ? 1 : 0) + (objective != null ? 1 : 0) + (minCompletions != null || maxCompletions != null ? 1 : 0)
                + (reason != null ? 1 : 0);
    }

    @Override
    public String describe() {
        return "quest " + quest + (states.isEmpty() ? "" : " in " + states) + (stage != null ? " at " + stage : "")
                + (objective != null ? " objective " + objective + (min != null ? " >= " + min : " done") : "")
                + (minCompletions != null ? " completed >= " + minCompletions : "")
                + (maxCompletions != null ? " completed <= " + maxCompletions : "")
                + (reason != null ? " failed by " + reason : "");
    }
}
