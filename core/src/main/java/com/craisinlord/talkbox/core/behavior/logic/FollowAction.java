package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record FollowAction(TbId npc, double distance, double speed, double teleportDistance, int durationTicks) implements Action {
    public static final double DEFAULT_DISTANCE = 3;
    public static final double DEFAULT_SPEED = 1.1;
    public static final double DEFAULT_TELEPORT = 24;

    public static FollowAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        double distance = BehaviorParser.distance(obj, "distance", DEFAULT_DISTANCE, ctx);
        double teleport = BehaviorParser.distance(obj, "teleport_distance", DEFAULT_TELEPORT, ctx);
        if (teleport <= distance + 1) {
            throw ctx.at("teleport_distance").fail("\"teleport_distance\" must be larger than \"distance\" + 1");
        }
        return new FollowAction(BehaviorJson.npc(obj, ctx), distance, BehaviorParser.speed(obj, "speed", DEFAULT_SPEED, ctx), teleport,
                BehaviorParser.seconds(obj, "duration", 0, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().follow(npc, distance, speed, teleportDistance, durationTicks);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Make " + BehaviorJson.npcLabel(npc) + " follow the player";
    }
}
