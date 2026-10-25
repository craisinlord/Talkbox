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

public record SetReputationAction(TbId faction, double value) implements Action {
    public SetReputationAction {
        Objects.requireNonNull(faction, "faction");
    }

    public static SetReputationAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new SetReputationAction(RelationshipJson.faction(obj, ctx), RelationshipJson.number(obj, "value", ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.relationshipControl().setReputation(faction, value);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Set reputation with " + faction + " to " + value;
    }
}
