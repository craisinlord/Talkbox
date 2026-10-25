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

public record ResetAffinityAction(TbId npc) implements Action {
    public static ResetAffinityAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new ResetAffinityAction(RelationshipJson.npc(obj, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ContextRefs.npc(ctx, npc).ifPresent(target -> ctx.relationshipControl().resetAffinity(target));
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Reset affinity with " + RelationshipJson.npcLabel(npc);
    }
}
