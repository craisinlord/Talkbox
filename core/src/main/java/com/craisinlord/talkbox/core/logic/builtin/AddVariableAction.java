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

public record AddVariableAction(VariableRef variable, double amount) implements Action {
    public AddVariableAction {
        Objects.requireNonNull(variable, "variable");
    }

    public static AddVariableAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "variable", "counter");
        VariableRef variable = LogicJson.requireVariable(obj, key == null ? "variable" : key, ctx);
        return new AddVariableAction(variable, JsonFields.optDouble(obj, "amount", 1, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.variables().add(variable, amount);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Add " + Value.of(amount).asString() + " to " + variable;
    }
}
