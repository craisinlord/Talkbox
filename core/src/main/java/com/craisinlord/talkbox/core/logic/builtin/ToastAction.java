package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ToastAction(String title, String subtitle, ItemStackSpec icon) implements Action {
    public ToastAction {
        Objects.requireNonNull(title, "title");
    }

    public static ToastAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String title = JsonFields.requireToken(obj, "title", ctx);
        String subtitle = JsonFields.optToken(obj, "subtitle", null, ctx);
        ItemStackSpec icon = null;
        if (JsonFields.has(obj, "icon")) {
            ItemMatcher item = LogicJson.requireItem(obj, "icon", ctx);
            if (item.tag()) {
                throw ctx.at("icon").fail("Toast icon must be an item id, not a tag");
            }
            icon = ItemStackSpec.of(item.id(), 1);
        }
        return new ToastAction(title, subtitle, icon);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().showToast(title, subtitle, icon);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Toast \"" + title + "\"";
    }
}
