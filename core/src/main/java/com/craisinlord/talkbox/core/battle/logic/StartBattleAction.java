package com.craisinlord.talkbox.core.battle.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record StartBattleAction(TbId battle) implements Action {
    public StartBattleAction {
        Objects.requireNonNull(battle, "battle");
    }

    public static StartBattleAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("type", "battle"));
        return new StartBattleAction(JsonFields.requireId(obj, "battle", ctx.defaultNamespace(), ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.battles().start(battle);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Start the battle " + battle;
    }
}
