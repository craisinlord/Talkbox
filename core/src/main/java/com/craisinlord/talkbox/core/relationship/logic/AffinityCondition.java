package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public record AffinityCondition(TbId npc, Comparison comparison) implements Condition {
    public AffinityCondition {
        Objects.requireNonNull(comparison, "comparison");
    }

    public static AffinityCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new AffinityCondition(RelationshipJson.npc(obj, ctx), Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> target = ContextRefs.npc(ctx, npc);
        RelationshipView view = ctx.relationships();
        return target.isPresent() && view.available() && comparison.test(view.affinity(target.get()));
    }

    @Override
    public String describe() {
        return "Affinity with " + RelationshipJson.npcLabel(npc) + " " + comparison.describe();
    }
}
