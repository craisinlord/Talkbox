package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.LogicParsing;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ConditionObjective(Condition condition, boolean sticky) implements ObjectiveLogic {
    public ConditionObjective {
        Objects.requireNonNull(condition, "condition");
    }

    public static ConditionObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        if (!json.has("condition")) {
            throw JsonFields.missing("condition", ctx);
        }
        return new ConditionObjective(
                LogicParsing.parseCondition(json.get("condition"), ctx.at("condition")),
                JsonFields.optBool(json, "sticky", true, ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (!(event instanceof QuestEvent.Poll)) {
            return progress;
        }
        if (condition.test(ctx)) {
            return required;
        }
        return sticky ? progress : 0;
    }

    @Override
    public String describe() {
        return "condition " + condition.describe();
    }
}
