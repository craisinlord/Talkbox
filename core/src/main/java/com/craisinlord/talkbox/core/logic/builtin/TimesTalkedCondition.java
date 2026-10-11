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
import java.util.Optional;

public record TimesTalkedCondition(TbId npc, Comparison comparison) implements Condition {
    public TimesTalkedCondition {
        Objects.requireNonNull(comparison, "comparison");
    }

    public static TimesTalkedCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        TbId npc = JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx);
        return new TimesTalkedCondition(npc, Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> target = ContextRefs.npc(ctx, npc);
        return target.isPresent() && comparison.test(ctx.memory().timesTalked(target.get()));
    }

    @Override
    public String describe() {
        return "Times talked to " + NpcLabels.of(npc) + " " + comparison.describe();
    }
}
