package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record AddAffinityAction(TbId npc, double amount, boolean spill, Notify notifyMode) implements Action {
    public static AddAffinityAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new AddAffinityAction(RelationshipJson.npc(obj, ctx), RelationshipJson.number(obj, "amount", ctx),
                JsonFields.optBool(obj, "spill", true, ctx), RelationshipJson.notify(obj, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ContextRefs.npc(ctx, npc).ifPresent(target -> ctx.relationshipControl().addAffinity(target, amount, spill, notifyMode));
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Add " + amount + " affinity with " + RelationshipJson.npcLabel(npc) + (spill ? "" : " (no spill)");
    }
}
