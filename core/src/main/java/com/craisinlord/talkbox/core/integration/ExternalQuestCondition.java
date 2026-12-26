package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestState;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.ConditionFactory;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ExternalQuestCondition(String system, String quest, String task, StateQuery state, Comparison progress) implements Condition {
    public ExternalQuestCondition {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(state, "state");
    }

    public record Spec(String system, String displayName, String questKey, boolean tasks, boolean taskNeedsQuest) {
        public Spec {
            Objects.requireNonNull(system, "system");
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(questKey, "questKey");
        }
    }

    public static ConditionFactory factory(Spec spec) {
        return (json, ctx) -> parse(spec, JsonFields.objectOrEmpty(json, ctx), ctx);
    }

    public static ConditionFactory generic() {
        return (json, ctx) -> {
            JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
            String system = JsonFields.requireToken(obj, "system", ctx);
            return parse(new Spec(system, system, "quest", true, false), obj, ctx);
        };
    }

    static ExternalQuestCondition parse(Spec spec, JsonObject obj, ParseContext ctx) throws ContentException {
        String quest = blankToNull(JsonFields.optString(obj, spec.questKey(), null, ctx));
        String task = spec.tasks() && !spec.questKey().equals("task") ? blankToNull(JsonFields.optString(obj, "task", null, ctx)) : null;
        if (quest == null && task == null) {
            throw ctx.fail(spec.tasks() && !spec.questKey().equals("task")
                    ? "Expected \"" + spec.questKey() + "\" or \"task\""
                    : "Missing \"" + spec.questKey() + "\"");
        }
        if (task != null && quest == null && spec.taskNeedsQuest()) {
            throw ctx.fail("A \"task\" needs its \"" + spec.questKey() + "\" too");
        }
        String stateKey = JsonFields.optString(obj, "state", ExternalQuestState.COMPLETED.key(), ctx);
        StateQuery state = StateQuery.parse(stateKey)
                .orElseThrow(() -> ctx.at("state").fail("Unknown state \"" + stateKey + "\"; use one of " + StateQuery.KEYS));
        Comparison progress = null;
        if (Comparison.isPresent(obj)) {
            if (task == null) {
                throw ctx.fail("Progress comparisons need a \"task\"");
            }
            progress = Comparison.parse(obj, ctx);
        }
        if (!ExternalQuests.GLOBAL.isPresent(spec.system())) {
            ctx.info(spec.displayName() + " is not installed, so this condition is always false");
        }
        return new ExternalQuestCondition(spec.system(), quest, task, state, progress);
    }

    @Override
    public boolean test(EvalContext ctx) {
        if (!ExternalQuests.GLOBAL.requirePresent(system)) {
            return false;
        }
        if (progress != null) {
            return progress.test((double) ExternalQuests.GLOBAL.taskProgress(system, ctx.playerId(), quest, task));
        }
        if (task != null) {
            return state.test(ExternalQuests.GLOBAL.taskState(system, ctx.playerId(), quest, task));
        }
        return state.test(ExternalQuests.GLOBAL.questState(system, ctx.playerId(), quest));
    }

    @Override
    public String describe() {
        StringBuilder out = new StringBuilder("Requires ").append(system);
        if (quest != null) {
            out.append(" quest ").append(quest);
        }
        if (task != null) {
            out.append(" task ").append(task);
        }
        if (progress != null) {
            out.append(" progress ").append(progress.describe());
        } else {
            out.append(" ").append(state.key());
        }
        return out.toString();
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
