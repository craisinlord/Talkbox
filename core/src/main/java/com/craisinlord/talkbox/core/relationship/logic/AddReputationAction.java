package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record AddReputationAction(TbId faction, double amount, boolean spill) implements Action {
    public AddReputationAction {
        Objects.requireNonNull(faction, "faction");
    }

    public static AddReputationAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new AddReputationAction(RelationshipJson.faction(obj, ctx), RelationshipJson.number(obj, "amount", ctx),
                JsonFields.optBool(obj, "spill", true, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.relationshipControl().addReputation(faction, amount, spill);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Add " + amount + " reputation with " + faction + (spill ? "" : " (no spill)");
    }
}
