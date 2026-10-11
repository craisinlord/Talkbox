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

public record SeenNodeCondition(TbId dialogue, String node) implements Condition {
    public SeenNodeCondition {
        Objects.requireNonNull(node, "node");
    }

    public static SeenNodeCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String node = JsonFields.requireToken(obj, "node", ctx);
        return new SeenNodeCondition(JsonFields.optId(obj, "dialogue", ctx.defaultNamespace(), ctx), node);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ContextRefs.dialogue(ctx, dialogue).map(id -> ctx.memory().seenNode(id, node)).orElse(false);
    }

    @Override
    public String describe() {
        return "Has seen node " + NpcLabels.dialogue(dialogue) + node;
    }
}
