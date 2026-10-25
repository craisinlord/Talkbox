package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record NpcAliveCondition(TbId npc) implements Condition {
    public static NpcAliveCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            return new NpcAliveCondition(null);
        }
        JsonObject obj = JsonFields.object(json, ctx);
        return new NpcAliveCondition(BehaviorJson.npc(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.npcAlive(npc);
    }

    @Override
    public String describe() {
        return BehaviorJson.npcLabel(npc) + " is alive";
    }
}
