package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record NpcSideCondition(TbId npc, CombatSide side) implements Condition {
    public NpcSideCondition {
        Objects.requireNonNull(side, "side");
    }

    public static NpcSideCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "npc", "side"));
        String name = JsonFields.optToken(obj, "side", CombatSide.HOSTILE.serializedName(), ctx);
        CombatSide side = CombatSide.byName(name);
        if (side == null) {
            throw ctx.at("side").fail("Unknown side '" + name + "'; expected hostile or player");
        }
        return new NpcSideCondition(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx), side);
    }

    @Override
    public boolean test(EvalContext ctx) {
        TbId target = npc != null ? npc : ctx.npcId().orElse(null);
        return target != null && ctx.battles().side(target) == side;
    }

    @Override
    public String describe() {
        return (npc == null ? "the NPC" : npc.toString()) + " is on the " + side.serializedName() + " side";
    }
}
