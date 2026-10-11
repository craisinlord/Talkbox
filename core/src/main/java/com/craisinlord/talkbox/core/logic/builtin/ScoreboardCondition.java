package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.OptionalInt;

public record ScoreboardCondition(String objective, Comparison comparison) implements Condition {
    public ScoreboardCondition {
        Objects.requireNonNull(objective, "objective");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static ScoreboardCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String objective = JsonFields.requireToken(obj, "objective", ctx);
        return new ScoreboardCondition(objective, Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        OptionalInt score = ctx.world().score(objective);
        return score.isPresent() && comparison.test(score.getAsInt());
    }

    @Override
    public String describe() {
        return "Score " + objective + " " + comparison.describe();
    }
}
