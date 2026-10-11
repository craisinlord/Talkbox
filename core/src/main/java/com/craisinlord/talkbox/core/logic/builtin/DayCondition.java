package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record DayCondition(int modulo, Comparison comparison) implements Condition {
    public DayCondition {
        Objects.requireNonNull(comparison, "comparison");
        if (modulo < 0) {
            throw new IllegalArgumentException("modulo must be >= 0");
        }
    }

    public static DayCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        int modulo = JsonFields.optInt(obj, "modulo", 0, 1, ctx);
        return new DayCondition(modulo, Comparison.parse(obj, ctx));
    }

    public long dayValue(long day) {
        return modulo > 0 ? Math.floorMod(day, (long) modulo) : day;
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test(dayValue(ctx.world().day()));
    }

    @Override
    public String describe() {
        return (modulo > 0 ? "Day % " + modulo : "Day") + " " + comparison.describe();
    }
}
