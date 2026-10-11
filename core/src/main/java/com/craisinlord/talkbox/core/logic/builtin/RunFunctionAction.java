package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record RunFunctionAction(TbId function) implements Action {
    public RunFunctionAction {
        Objects.requireNonNull(function, "function");
    }

    public static RunFunctionAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new RunFunctionAction(JsonFields.requireId(obj, "function", ctx.defaultNamespace(), ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().runFunction(function);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Run function " + function;
    }
}
