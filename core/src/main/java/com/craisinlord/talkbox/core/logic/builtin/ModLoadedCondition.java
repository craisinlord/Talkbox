package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ModLoadedCondition(String mod) implements Condition {
    public ModLoadedCondition {
        Objects.requireNonNull(mod, "mod");
    }

    public static ModLoadedCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new ModLoadedCondition(JsonFields.requireToken(obj, "mod", ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.world().isModLoaded(mod);
    }

    @Override
    public String describe() {
        return "Requires mod " + mod;
    }
}
