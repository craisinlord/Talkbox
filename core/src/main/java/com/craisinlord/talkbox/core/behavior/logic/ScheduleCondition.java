package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ScheduleCondition(String block, TbId npc) implements Condition {
    public ScheduleCondition {
        Objects.requireNonNull(block, "block");
    }

    public static ScheduleCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new ScheduleCondition(JsonFields.requireToken(obj, "block", ctx), BehaviorJson.npc(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.npcStatus(npc).map(status -> block.equals(status.block())).orElse(false);
    }

    @Override
    public String describe() {
        return BehaviorJson.npcLabel(npc) + " is in schedule block " + block;
    }
}
