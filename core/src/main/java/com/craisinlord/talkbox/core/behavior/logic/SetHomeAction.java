package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record SetHomeAction(TbId npc, PlaceRef to) implements Action {
    public SetHomeAction {
        to = to == null ? PlaceRef.HERE : to;
    }

    public static SetHomeAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        PlaceRef to = JsonFields.has(obj, "to") ? PlaceParser.parse(obj.get("to"), ctx.at("to")) : PlaceRef.HERE;
        return new SetHomeAction(BehaviorJson.npc(obj, ctx), to);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().setHome(npc, to);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Set the home of " + BehaviorJson.npcLabel(npc) + " to " + to;
    }
}
