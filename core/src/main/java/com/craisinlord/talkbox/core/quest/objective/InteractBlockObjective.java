package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonObject;

public record InteractBlockObjective(IdMatcher block, TbId npc) implements ObjectiveLogic {
    public InteractBlockObjective {
        if (block == null && npc == null) {
            throw new IllegalArgumentException("block or npc required");
        }
    }

    public static InteractBlockObjective parse(JsonObject json, ParseContext ctx) throws ContentException {
        IdMatcher block = ObjectiveJson.optMatcher(json, "block", QuestObjectives.MINECRAFT, ctx);
        TbId npc = JsonFields.optId(json, "npc", ctx.defaultNamespace(), ctx);
        if (block == null && npc == null) {
            throw ctx.fail("interact_block needs \"block\" or \"npc\"");
        }
        return new InteractBlockObjective(block, npc);
    }

    @Override
    public int update(QuestEvent event, int progress, int required, EvalContext ctx) {
        if (event instanceof QuestEvent.BlockInteract interact
                && (block == null || block.matches(interact.block(), interact.tags()))
                && (npc == null || npc.equals(interact.boundNpc()))) {
            return progress + 1;
        }
        return progress;
    }

    @Override
    public String describe() {
        return "interact with " + (npc != null ? npc : block);
    }
}
