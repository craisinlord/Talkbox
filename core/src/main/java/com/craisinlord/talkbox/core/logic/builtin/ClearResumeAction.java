package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record ClearResumeAction(TbId npc, TbId dialogue, boolean all) implements Action {
    public static ClearResumeAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        ClearResumeAction action = new ClearResumeAction(JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx),
                JsonFields.optId(obj, "dialogue", ctx.defaultNamespace(), ctx), JsonFields.optBool(obj, "all", false, ctx));
        if (action.all() && (action.npc() != null || action.dialogue() != null)) {
            throw ctx.fail("Use either \"all\" or \"npc\"/\"dialogue\", not both");
        }
        return action;
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        if (all) {
            ctx.resumes().clear(null, null);
            return ActionResult.DONE;
        }
        TbId target = npc != null || dialogue != null ? npc : ctx.npcId().orElse(null);
        if (target != null || dialogue != null) {
            ctx.resumes().clear(target, dialogue);
        }
        return ActionResult.DONE;
    }

    @Override
    public String describe() {
        return all ? "Forget every unfinished conversation" : "Forget the unfinished conversation"
                + (npc == null && dialogue != null ? "" : " with " + NpcLabels.of(npc)) + (dialogue == null ? "" : " in " + dialogue);
    }
}
