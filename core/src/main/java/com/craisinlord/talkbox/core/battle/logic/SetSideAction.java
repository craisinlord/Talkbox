package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

public record SetSideAction(TbId npc, CombatSide side) implements Action {
    public static final String DEFAULT = "default";

    public static SetSideAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "npc", "side"));
        String name = JsonFields.requireToken(obj, "side", ctx);
        CombatSide side = DEFAULT.equals(name) ? null : CombatSide.byName(name);
        if (side == null && !DEFAULT.equals(name)) {
            throw ctx.at("side").fail("Unknown side '" + name + "'; expected hostile, player or default");
        }
        return new SetSideAction(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx), side);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        TbId target = npc != null ? npc : ctx.npcId().orElse(null);
        if (target != null) {
            ctx.battles().setSide(target, side);
        }
        return ActionResult.done();
    }

    @Override
    public String describe() {
        String who = npc == null ? "the NPC" : npc.toString();
        return side == null ? "Put " + who + " back on the side its file gives it" : "Put " + who + " on the " + side.serializedName() + " side";
    }
}
