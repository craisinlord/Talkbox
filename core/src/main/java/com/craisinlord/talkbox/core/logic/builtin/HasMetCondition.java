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

public record HasMetCondition(TbId npc) implements Condition {
    public static HasMetCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new HasMetCondition(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ContextRefs.npc(ctx, npc).map(id -> ctx.memory().hasMet(id)).orElse(false);
    }

    @Override
    public String describe() {
        return "Has met " + NpcLabels.of(npc);
    }
}
