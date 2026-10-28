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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record TurnInQuestAction(TbId quest, Map<String, String> choices) implements Action {
    public TurnInQuestAction {
        Objects.requireNonNull(quest, "quest");
        choices = choices == null ? Map.of() : Map.copyOf(choices);
    }

    public static TurnInQuestAction parse(JsonElement element, ParseContext ctx) throws ContentException {
        JsonObject json = JsonFields.object(element, ctx);
        Map<String, String> choices = new LinkedHashMap<>();
        JsonObject choiceObject = JsonFields.optObject(json, "choices", ctx);
        if (choiceObject != null) {
            for (String group : choiceObject.keySet()) {
                choices.put(group, JsonFields.requireString(choiceObject, group, ctx.at("choices")));
            }
        }
        return new TurnInQuestAction(JsonFields.requireId(json, "quest", ctx.defaultNamespace(), ctx), choices);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        if (ctx.questControl() instanceof QuestService service) {
            service.turnIn(quest, choices);
        } else {
            ctx.questControl().turnIn(quest);
        }
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "turn in quest " + quest + (choices.isEmpty() ? "" : " choosing " + choices);
    }
}
