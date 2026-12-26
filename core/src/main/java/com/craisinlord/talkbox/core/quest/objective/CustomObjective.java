package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;

public record CustomObjective(TbId event) implements ObjectiveLogic {
    public static CustomObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new CustomObjective(JsonFields.optId(json, "event", ctx.defaultNamespace(), ctx));
    }

    @Override
    public int update(QuestEvent questEvent, int progress, int required, EvalContext ctx) {
        if (event != null && questEvent instanceof QuestEvent.Custom custom && event.equals(custom.key())) {
            return (int) Math.max(0, Math.min(required, (long) progress + custom.amount()));
        }
        return progress;
    }

    @Override
    public String describe() {
        return event == null ? "custom" : "custom " + event;
    }
}
