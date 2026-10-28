package com.craisinlord.talkbox.core.quest.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.engine.QuestService;
import com.google.gson.JsonElement;
import java.util.Objects;

public record QuestAvailableCondition(TbId quest) implements Condition {
    public QuestAvailableCondition {
        Objects.requireNonNull(quest, "quest");
    }

    public static QuestAvailableCondition parse(JsonElement element, ParseContext ctx) throws ContentException {
        return new QuestAvailableCondition(JsonFields.requireId(JsonFields.object(element, ctx), "quest", ctx.defaultNamespace(), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        if (ctx.quests() instanceof QuestService service) {
            return service.availability(quest).canStart();
        }
        return ctx.quests().state(quest) == QuestState.NOT_STARTED;
    }

    @Override
    public String describe() {
        return "quest " + quest + " available";
    }
}
