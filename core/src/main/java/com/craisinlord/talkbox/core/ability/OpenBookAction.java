package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import java.util.Objects;

public record OpenBookAction(TbId book, TbId entry, int page) implements Action {
    public OpenBookAction {
        Objects.requireNonNull(book, "book");
        page = Math.max(0, page);
    }

    public static OpenBookAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "book", "entry", "page");
        TbId book = JsonFields.parseId(fields.requireString("book"), "patchouli", fields.at("book"));
        TbId entry = fields.has("entry") ? JsonFields.parseId(fields.requireString("entry"), book.namespace(), fields.at("entry")) : null;
        int page = fields.optInt("page", 0);
        if (page < 0) {
            throw fields.at("page").fail("\"page\" must be 0 or more");
        }
        if (page > 0 && entry == null) {
            fields.at("page").warn("\"page\" needs an \"entry\"; the book opens where the player left it");
        }
        if (!AbilityIntegrations.active(AbilityIntegrations.PATCHOULI)) {
            ctx.info("Patchouli is not active, so this action does nothing");
        }
        fields.finish();
        return new OpenBookAction(book, entry, page);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        AbilityQueries.GLOBAL.openBook(ctx.playerId(), book, entry, page);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Opens the book " + book + (entry == null ? "" : " at " + entry + (page > 0 ? " page " + page : ""));
    }
}
