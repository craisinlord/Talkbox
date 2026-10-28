package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record QuestProgressAction(TbId quest, String objective, int amount) implements Action {
    public QuestProgressAction {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(objective, "objective");
    }

    public static QuestProgressAction parse(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject json = JsonFields.object(element, ctx);
        return new QuestProgressAction(
                JsonFields.requireId(json, "quest", ctx.defaultNamespace(), ctx),
                JsonFields.requireString(json, "objective", ctx),
                JsonFields.optInt(json, "amount", 1, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.questControl().addProgress(quest, objective, amount);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "progress quest " + quest + " objective " + objective + " by " + amount;
    }
}
