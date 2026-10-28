package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record TalkToObjective(TbId npc) implements ObjectiveLogic {
    public TalkToObjective {
        Objects.requireNonNull(npc, "npc");
    }

    public static TalkToObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new TalkToObjective(JsonFields.requireId(json, "npc", ctx.defaultNamespace(), ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.Talk talk && npc.equals(talk.npc())) {
            return progress + 1;
        }
        return progress;
    }

    @Override
    public String describe() {
        return "talk to " + npc;
    }
}
