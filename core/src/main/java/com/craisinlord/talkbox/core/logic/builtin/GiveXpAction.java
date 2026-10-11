package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record GiveXpAction(int amount, boolean levels) implements Action {
    public static GiveXpAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        boolean hasAmount = JsonFields.has(obj, "amount");
        boolean hasLevels = JsonFields.has(obj, "levels");
        if (hasAmount == hasLevels) {
            throw ctx.fail("Expected exactly one of \"amount\" (points) or \"levels\"");
        }
        String key = hasLevels ? "levels" : "amount";
        return new GiveXpAction(JsonFields.requireInt(obj, key, Integer.MIN_VALUE, ctx), hasLevels);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.effects().giveExperience(amount, levels);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Give " + amount + (levels ? " XP levels" : " XP");
    }
}
