package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record HasResumePointCondition(TbId npc, TbId dialogue) implements Condition {
    public static HasResumePointCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new HasResumePointCondition(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx),
                JsonFields.optId(obj, "dialogue", ctx.defaultNamespace(), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        TbId target = npc != null || dialogue != null ? npc : ctx.npcId().orElse(null);
        return ctx.resumes().has(target, dialogue);
    }

    @Override
    public String describe() {
        return "Has an unfinished conversation" + (npc == null && dialogue != null ? "" : " with " + NpcLabels.of(npc))
                + (dialogue == null ? "" : " in " + dialogue);
    }
}
