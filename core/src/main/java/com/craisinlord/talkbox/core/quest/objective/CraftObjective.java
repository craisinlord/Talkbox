package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record CraftObjective(IdMatcher item) implements ObjectiveLogic {
    public CraftObjective {
        Objects.requireNonNull(item, "item");
    }

    public static CraftObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new CraftObjective(ObjectiveJson.matcher(json, "item", QuestObjectives.MINECRAFT, ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.Craft craft && item.matches(craft.item(), craft.tags())) {
            return progress + craft.count();
        }
        return progress;
    }

    @Override
    public String describe() {
        return "craft " + item;
    }
}
