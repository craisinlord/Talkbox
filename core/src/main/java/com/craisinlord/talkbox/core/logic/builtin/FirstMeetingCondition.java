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

public record FirstMeetingCondition(TbId npc) implements Condition {
    public static FirstMeetingCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new FirstMeetingCondition(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ContextRefs.npc(ctx, npc).map(id -> !ctx.memory().hasMet(id)).orElse(false);
    }

    @Override
    public String describe() {
        return "First meeting with " + NpcLabels.of(npc);
    }
}
