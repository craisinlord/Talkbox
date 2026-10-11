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

public record NodeVisitsCondition(TbId dialogue, String node, Comparison comparison) implements Condition {
    public NodeVisitsCondition {
        Objects.requireNonNull(node, "node");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static NodeVisitsCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String node = JsonFields.requireToken(obj, "node", ctx);
        TbId dialogue = JsonFields.optId(obj, "dialogue", ctx.defaultNamespace(), ctx);
        return new NodeVisitsCondition(dialogue, node, Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> target = ContextRefs.dialogue(ctx, dialogue);
        return target.isPresent() && comparison.test(ctx.memory().nodeVisits(target.get(), node));
    }

    @Override
    public String describe() {
        return "Visits to node " + NpcLabels.dialogue(dialogue) + node + " " + comparison.describe();
    }
}
