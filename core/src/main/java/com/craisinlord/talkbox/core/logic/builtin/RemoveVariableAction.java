package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record RemoveVariableAction(VariableRef variable) implements Action {
    public RemoveVariableAction {
        Objects.requireNonNull(variable, "variable");
    }

    public static RemoveVariableAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "variable", "flag");
        return new RemoveVariableAction(LogicJson.requireVariable(obj, key == null ? "variable" : key, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.variables().remove(variable);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Remove " + variable;
    }
}
