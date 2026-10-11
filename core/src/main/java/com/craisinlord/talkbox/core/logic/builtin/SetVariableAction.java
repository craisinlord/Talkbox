package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record SetVariableAction(VariableRef variable, Value value) implements Action {
    public SetVariableAction {
        Objects.requireNonNull(variable, "variable");
        Objects.requireNonNull(value, "value");
    }

    public static SetVariableAction parseFlag(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "flag", "variable");
        VariableRef variable = LogicJson.requireVariable(obj, key == null ? "flag" : key, ctx);
        Value value = JsonFields.has(obj, "value") ? LogicJson.requireValue(obj, "value", ctx) : Value.TRUE;
        return new SetVariableAction(variable, value);
    }

    public static SetVariableAction parseVariable(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        VariableRef variable = LogicJson.requireVariable(obj, "variable", ctx);
        return new SetVariableAction(variable, LogicJson.requireValue(obj, "value", ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.variables().set(variable, value);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Set " + variable + " = " + LogicJson.describeValue(value);
    }
}
