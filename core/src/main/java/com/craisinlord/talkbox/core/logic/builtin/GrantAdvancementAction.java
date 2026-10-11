package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record GrantAdvancementAction(TbId advancement) implements Action {
    public GrantAdvancementAction {
        Objects.requireNonNull(advancement, "advancement");
    }

    public static GrantAdvancementAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new GrantAdvancementAction(JsonFields.requireId(obj, "advancement", ContextRefs.MINECRAFT, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().grantAdvancement(advancement);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Grant advancement " + advancement;
    }
}
