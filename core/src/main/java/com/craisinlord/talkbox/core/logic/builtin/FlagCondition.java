package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ValueOps;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record FlagCondition(VariableRef flag, Value expected) implements Condition {
    public FlagCondition {
        Objects.requireNonNull(flag, "flag");
    }

    public static FlagCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "flag", "variable");
        VariableRef flag = LogicJson.requireVariable(obj, key == null ? "flag" : key, ctx);
        Value expected = JsonFields.has(obj, "equals") ? LogicJson.requireValue(obj, "equals", ctx) : null;
        return new FlagCondition(flag, expected);
    }

    @Override
    public boolean test(EvalContext ctx) {
        Value actual = ctx.variables().get(flag);
        return expected == null ? actual.asBoolean() : ValueOps.equal(actual, expected);
    }

    @Override
    public String describe() {
        return expected == null ? "Requires flag " + flag : "Requires " + flag + " == " + LogicJson.describeValue(expected);
    }
}
