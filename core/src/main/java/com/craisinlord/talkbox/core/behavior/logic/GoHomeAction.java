package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;

public record GoHomeAction(TbId npc) implements Action {
    public static GoHomeAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        return new GoHomeAction(BehaviorJson.npc(JsonFields.objectOrEmpty(json, ctx), ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().goHome(npc);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Send " + BehaviorJson.npcLabel(npc) + " home";
    }
}
