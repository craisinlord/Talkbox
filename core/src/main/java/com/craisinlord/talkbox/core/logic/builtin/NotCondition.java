package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record NotCondition(Condition child) implements Condition {
    public NotCondition {
        Objects.requireNonNull(child, "child");
    }

    public static NotCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "not", "condition");
        if (key == null) {
            throw ctx.fail("Missing required field \"condition\" (or \"not\")");
        }
        return new NotCondition(LogicParsing.parseCondition(obj.get(key), ctx.at(key)));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return !child.test(ctx);
    }

    @Override
    public int specificity() {
        return child.specificity();
    }

    @Override
    public String describe() {
        return "Not (" + child.describe() + ")";
    }
}
