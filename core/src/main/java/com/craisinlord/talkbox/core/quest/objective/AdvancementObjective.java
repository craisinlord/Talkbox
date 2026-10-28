package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record AdvancementObjective(TbId advancement) implements ObjectiveLogic {
    public AdvancementObjective {
        Objects.requireNonNull(advancement, "advancement");
    }

    public static AdvancementObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new AdvancementObjective(JsonFields.requireId(json, "advancement", QuestObjectives.MINECRAFT, ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.AdvancementEarned earned && advancement.equals(earned.advancement())) {
            return required;
        }
        if (event instanceof QuestEvent.Poll && ctx.world().hasAdvancement(advancement)) {
            return required;
        }
        return progress;
    }

    @Override
    public String describe() {
        return "advancement " + advancement;
    }
}
