package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record AdvancementCondition(TbId advancement) implements Condition {
    public AdvancementCondition {
        Objects.requireNonNull(advancement, "advancement");
    }

    public static AdvancementCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new AdvancementCondition(JsonFields.requireId(obj, "advancement", ContextRefs.MINECRAFT, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.world().hasAdvancement(advancement);
    }

    @Override
    public String describe() {
        return "Requires advancement " + advancement;
    }
}
