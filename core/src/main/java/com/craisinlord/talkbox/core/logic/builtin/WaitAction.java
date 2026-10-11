package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public record WaitAction(int ticks) implements Action {
    public static final int TICKS_PER_SECOND = 20;

    public WaitAction {
        if (ticks < 0) {
            throw new IllegalArgumentException("ticks must be >= 0");
        }
    }

    public static WaitAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        boolean hasSeconds = JsonFields.has(obj, "seconds");
        boolean hasTicks = JsonFields.has(obj, "ticks");
        if (hasSeconds == hasTicks) {
            throw ctx.fail("Expected exactly one of \"seconds\" or \"ticks\"");
        }
        if (hasTicks) {
            return new WaitAction(JsonFields.requireInt(obj, "ticks", 0, ctx));
        }
        double seconds = JsonFields.requireDouble(obj, "seconds", ctx);
        if (seconds < 0 || seconds * TICKS_PER_SECOND > Integer.MAX_VALUE) {
            throw ctx.at("seconds").fail("Expected a non-negative duration but found " + obj.get("seconds"));
        }
        return new WaitAction((int) Math.round(seconds * TICKS_PER_SECOND));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        return ActionResult.waitTicks(ticks);
    }

    @Override
    public String describe() {
        return "Wait " + ticks + " ticks";
    }
}
