package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.behavior.server.BehaviorService;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record SetIdleAction(TbId npc, String idle, PlaceRef at, int durationTicks) implements Action {
    public SetIdleAction {
        Objects.requireNonNull(idle, "idle");
    }

    public static SetIdleAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        String idle = JsonFields.requireToken(obj, "idle", ctx);
        if (!BehaviorService.DEFAULT_IDLE.equals(idle) && !Activity.isKnown(idle)) {
            throw ctx.at("idle").fail("Unknown idle '" + idle + "'; expected default or one of " + String.join(", ", Activity.NAMES));
        }
        PlaceRef at = JsonFields.has(obj, "at") ? PlaceParser.parse(obj.get("at"), ctx.at("at")) : null;
        return new SetIdleAction(BehaviorJson.npc(obj, ctx), idle, at, BehaviorParser.seconds(obj, "duration", 0, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().setIdle(npc, idle, at, durationTicks);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Set the idle of " + BehaviorJson.npcLabel(npc) + " to " + idle + (at == null ? "" : " at " + at);
    }
}
