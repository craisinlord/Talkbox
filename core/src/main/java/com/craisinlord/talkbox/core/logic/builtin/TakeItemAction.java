package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record TakeItemAction(ItemMatcher item, int count) implements Action {
    public TakeItemAction {
        Objects.requireNonNull(item, "item");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }

    public static TakeItemAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        ItemMatcher item = LogicJson.requireItem(obj, "item", ctx);
        return new TakeItemAction(item, JsonFields.optInt(obj, "count", 1, 1, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().takeItems(item, count);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Take " + count + " × " + item;
    }
}
