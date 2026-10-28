package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.quest.engine.QuestService;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ChooseRewardAction(TbId quest, String group, String option) implements Action {
    public ChooseRewardAction {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(group, "group");
        Objects.requireNonNull(option, "option");
    }

    public static ChooseRewardAction parse(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject json = JsonFields.object(element, ctx);
        return new ChooseRewardAction(
                JsonFields.requireId(json, "quest", ctx.defaultNamespace(), ctx),
                JsonFields.requireString(json, "group", ctx),
                JsonFields.requireString(json, "option", ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        if (ctx.questControl() instanceof QuestService service) {
            service.chooseReward(quest, group, option);
        }
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "choose reward " + group + "=" + option + " for quest " + quest;
    }
}
