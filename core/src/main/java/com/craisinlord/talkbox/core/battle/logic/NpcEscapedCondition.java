package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

public record NpcEscapedCondition(TbId npc, int atLeast) implements Condition {
    public NpcEscapedCondition {
        atLeast = Math.max(1, atLeast);
    }

    public static NpcEscapedCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "npc", "at_least"));
        return new NpcEscapedCondition(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx), JsonFields.optInt(obj, "at_least", 1, 1, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        TbId target = npc != null ? npc : ctx.npcId().orElse(null);
        return target != null && ctx.battles().escapes(target) >= atLeast;
    }

    @Override
    public String describe() {
        return (npc == null ? "the NPC" : npc.toString()) + " escaped from the player at least " + atLeast + " time" + (atLeast == 1 ? "" : "s");
    }
}
