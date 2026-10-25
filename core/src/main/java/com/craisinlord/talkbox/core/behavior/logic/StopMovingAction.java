package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record StopMovingAction(TbId npc, Then then) implements Action {
    public StopMovingAction {
        then = then == null ? Then.RESUME : then;
    }

    public static StopMovingAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new StopMovingAction(BehaviorJson.npc(obj, ctx), BehaviorJson.then(obj, Then.RESUME, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().stop(npc, then);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Stop moving " + BehaviorJson.npcLabel(npc) + " then " + then.serializedName();
    }
}
