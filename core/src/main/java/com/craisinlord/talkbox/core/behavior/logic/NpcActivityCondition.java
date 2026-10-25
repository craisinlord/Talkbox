package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record NpcActivityCondition(String activity, TbId npc) implements Condition {
    public NpcActivityCondition {
        Objects.requireNonNull(activity, "activity");
    }

    public static NpcActivityCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        String activity = JsonFields.requireToken(obj, "activity", ctx);
        if (!NpcStatus.ACTIVITIES.contains(activity)) {
            throw ctx.at("activity").fail("Unknown activity '" + activity + "'; expected one of " + String.join(", ", NpcStatus.ACTIVITIES));
        }
        return new NpcActivityCondition(activity, BehaviorJson.npc(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.npcStatus(npc).map(status -> status.isActivity(activity, ctx.playerId())).orElse(false);
    }

    @Override
    public String describe() {
        return BehaviorJson.npcLabel(npc) + " is doing " + activity;
    }
}
