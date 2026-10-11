package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record GiveItemAction(ItemStackSpec stack, boolean toast) implements Action {
    public static final String TOAST = "toast";

    public GiveItemAction {
        Objects.requireNonNull(stack, "stack");
    }

    public static GiveItemAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        ItemMatcher item = LogicJson.requireItem(obj, "item", ctx);
        if (item.tag()) {
            throw ctx.at("item").fail("Cannot give a tag; use an item id");
        }
        int count = JsonFields.optInt(obj, "count", 1, 1, ctx);
        return new GiveItemAction(new ItemStackSpec(item.id(), count, item.components()), JsonFields.optBool(obj, TOAST, true, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        List<ReceivedItem> received = ctx.effects().giveItem(stack);
        ctx.itemsReceived(received, toast);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Give " + stack.count() + " × " + stack.item() + (stack.components() == null ? "" : stack.components());
    }
}
