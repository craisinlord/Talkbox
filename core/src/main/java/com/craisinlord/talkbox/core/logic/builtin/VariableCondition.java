package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record VariableCondition(VariableRef variable, Comparison comparison) implements Condition {
    public VariableCondition {
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static VariableCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "variable", "counter");
        VariableRef variable = LogicJson.requireVariable(obj, key == null ? "variable" : key, ctx);
        return new VariableCondition(variable, Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test(ctx.variables().get(variable));
    }

    @Override
    public String describe() {
        return "Requires " + variable + " " + comparison.describe();
    }
}
