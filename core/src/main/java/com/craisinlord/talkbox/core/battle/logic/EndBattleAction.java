package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Locale;

public record EndBattleAction(TbId battle, BattleAccess.Outcome outcome) implements Action {
    public static EndBattleAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "battle", "outcome"));
        String name = JsonFields.optToken(obj, "outcome", "won", ctx);
        BattleAccess.Outcome outcome;
        if ("won".equals(name)) {
            outcome = BattleAccess.Outcome.WON;
        } else if ("lost".equals(name)) {
            outcome = BattleAccess.Outcome.LOST;
        } else {
            throw ctx.at("outcome").fail("Unknown outcome '" + name + "'; expected won or lost");
        }
        return new EndBattleAction(JsonFields.optId(obj, "battle", ctx.defaultNamespace(), ctx), outcome);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.battles().end(battle, outcome);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "End " + (battle == null ? "the running battle" : "the battle " + battle) + " as " + outcome.name().toLowerCase(Locale.ROOT);
    }
}
