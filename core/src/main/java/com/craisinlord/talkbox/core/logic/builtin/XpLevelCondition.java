package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import java.util.Objects;

public record XpLevelCondition(Comparison comparison) implements Condition {
    public XpLevelCondition {
        Objects.requireNonNull(comparison, "comparison");
    }

    public static XpLevelCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        return new XpLevelCondition(Comparison.parse(JsonFields.objectOrEmpty(json, ctx), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test(ctx.world().experienceLevel());
    }

    @Override
    public String describe() {
        return "XP level " + comparison.describe();
    }
}
