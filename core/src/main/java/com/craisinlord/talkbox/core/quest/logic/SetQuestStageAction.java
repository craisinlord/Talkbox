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

public record SetQuestStageAction(TbId quest, String stage) implements Action {
    public SetQuestStageAction {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(stage, "stage");
    }

    public static SetQuestStageAction parse(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject json = JsonFields.object(element, ctx);
        return new SetQuestStageAction(JsonFields.requireId(json, "quest", ctx.defaultNamespace(), ctx), JsonFields.requireString(json, "stage", ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.questControl().setStage(quest, stage);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "set quest " + quest + " stage " + stage;
    }
}
