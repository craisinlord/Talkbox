package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record HandInObjective(IdMatcher item, TbId npc) implements ObjectiveLogic {
    public HandInObjective {
        Objects.requireNonNull(item, "item");
    }

    public static HandInObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new HandInObjective(
                ObjectiveJson.matcher(json, "item", QuestObjectives.MINECRAFT, ctx),
                JsonFields.optId(json, "npc", ctx.defaultNamespace(), ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.HandIn handIn
                && item.matches(handIn.item(), handIn.tags())
                && (npc == null || npc.equals(handIn.npc()))) {
            return progress + handIn.count();
        }
        return progress;
    }

    @Override
    public String describe() {
        return "hand in " + item + (npc == null ? "" : " to " + npc);
    }
}
