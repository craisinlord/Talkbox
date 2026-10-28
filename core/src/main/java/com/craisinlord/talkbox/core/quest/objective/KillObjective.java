package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record KillObjective(IdMatcher entity) implements ObjectiveLogic {
    public KillObjective {
        Objects.requireNonNull(entity, "entity");
    }

    public static KillObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new KillObjective(ObjectiveJson.matcher(json, "entity", QuestObjectives.MINECRAFT, ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.Kill kill && entity.matches(kill.entityType(), kill.tags())) {
            return progress + 1;
        }
        return progress;
    }

    @Override
    public String describe() {
        return "kill " + entity;
    }
}
