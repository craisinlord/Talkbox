package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ChoiceTakenCondition(String choice) implements Condition {
    public ChoiceTakenCondition {
        Objects.requireNonNull(choice, "choice");
    }

    public static ChoiceTakenCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new ChoiceTakenCondition(JsonFields.requireToken(obj, "choice", ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.memory().choiceTaken(ContextRefs.choice(ctx, choice));
    }

    @Override
    public String describe() {
        return "Has chosen " + choice;
    }
}
