package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ReachNodeObjective(TbId dialogue, String node) implements ObjectiveLogic {
    public ReachNodeObjective {
        Objects.requireNonNull(dialogue, "dialogue");
        Objects.requireNonNull(node, "node");
    }

    public static ReachNodeObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        return new ReachNodeObjective(
                JsonFields.requireId(json, "dialogue", ctx.defaultNamespace(), ctx),
                JsonFields.requireString(json, "node", ctx));
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.NodeReached reached && dialogue.equals(reached.dialogue()) && node.equals(reached.node())) {
            return progress + 1;
        }
        return progress;
    }

    @Override
    public String describe() {
        return "reach " + dialogue + "#" + node;
    }
}
