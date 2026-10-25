package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record SetAffinityAction(TbId npc, double value) implements Action {
    public static SetAffinityAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new SetAffinityAction(RelationshipJson.npc(obj, ctx), RelationshipJson.number(obj, "value", ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ContextRefs.npc(ctx, npc).ifPresent(target -> ctx.relationshipControl().setAffinity(target, value));
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Set affinity with " + RelationshipJson.npcLabel(npc) + " to " + value;
    }
}
