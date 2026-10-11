package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;

public final class EndAction implements Action {
    public static final EndAction INSTANCE = new EndAction();
    private static final ActionResult END = new ActionResult.EndConversation();

    private EndAction() {}

    public static EndAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields.objectOrEmpty(json, ctx);
        return INSTANCE;
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        return END;
    }

    @Override
    public String describe() {
        return "End conversation";
    }
}
