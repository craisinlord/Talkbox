package com.craisinlord.talkbox.core.integration;

import com.craisinlord.talkbox.core.api.integration.ExternalQuestOp;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionFactory;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ExternalQuestAction(String system, ExternalQuestOp op) implements Action {
    public ExternalQuestAction {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(op, "op");
    }

    public enum TaskMode { NONE, OPTIONAL, REQUIRED }

    public record Spec(String system, String displayName, String verb, String questKey, boolean questRequired, TaskMode task, boolean amount) {
        public Spec {
            Objects.requireNonNull(system, "system");
            Objects.requireNonNull(displayName, "displayName");
            Objects.requireNonNull(verb, "verb");
            Objects.requireNonNull(questKey, "questKey");
            Objects.requireNonNull(task, "task");
        }
    }

    public static ActionFactory factory(Spec spec) {
        return (json, ctx) -> parse(spec, JsonFields.objectOrEmpty(json, ctx), ctx);
    }

    public static ActionFactory generic() {
        return (json, ctx) -> {
            JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
            String system = JsonFields.requireToken(obj, "system", ctx);
            String verb = JsonFields.requireToken(obj, "verb", ctx);
            return parse(new Spec(system, system, verb, "quest", false, TaskMode.OPTIONAL, true), obj, ctx);
        };
    }

    static ExternalQuestAction parse(Spec spec, JsonObject obj, ParseContext ctx) throws ContentException {
        String quest = ExternalQuestCondition.blankToNull(JsonFields.optString(obj, spec.questKey(), null, ctx));
        String task = spec.task() == TaskMode.NONE ? null : ExternalQuestCondition.blankToNull(JsonFields.optString(obj, "task", null, ctx));
        if (spec.questRequired() && quest == null) {
            throw JsonFields.missing(spec.questKey(), ctx);
        }
        if (spec.task() == TaskMode.REQUIRED && task == null) {
            throw JsonFields.missing("task", ctx);
        }
        if (quest == null && task == null) {
            throw ctx.fail(spec.task() == TaskMode.NONE
                    ? "Missing \"" + spec.questKey() + "\""
                    : "Expected \"" + spec.questKey() + "\" or \"task\"");
        }
        long amount = 1L;
        if (spec.amount()) {
            amount = JsonFields.optLong(obj, "amount", 1L, ctx);
            if (amount < 1L) {
                throw ctx.at("amount").fail("Expected a positive amount but found " + amount);
            }
        }
        if (!ExternalQuests.GLOBAL.isPresent(spec.system())) {
            ctx.info(spec.displayName() + " is not installed, so this action does nothing");
        }
        return new ExternalQuestAction(spec.system(), new ExternalQuestOp(spec.verb(), quest, task, amount));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ExternalQuests.GLOBAL.perform(system, ctx.playerId(), op);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return system + ": " + op.describe();
    }
}
