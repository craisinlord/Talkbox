package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record GiveLootAction(TbId lootTable, boolean toast) implements Action {
    public GiveLootAction {
        Objects.requireNonNull(lootTable, "lootTable");
    }

    public static GiveLootAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String key = JsonFields.firstPresent(obj, "loot_table", "table");
        return new GiveLootAction(JsonFields.requireId(obj, key == null ? "loot_table" : key, ContextRefs.MINECRAFT, ctx),
                JsonFields.optBool(obj, GiveItemAction.TOAST, true, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        List<ReceivedItem> received = ctx.effects().giveLootTable(lootTable);
        ctx.itemsReceived(received, toast);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Give loot " + lootTable;
    }
}
