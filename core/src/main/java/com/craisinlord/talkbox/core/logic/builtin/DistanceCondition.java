package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import java.util.Objects;

public record DistanceCondition(Comparison comparison) implements Condition {
    public DistanceCondition {
        Objects.requireNonNull(comparison, "comparison");
    }

    public static DistanceCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        return new DistanceCondition(Comparison.parse(JsonFields.objectOrEmpty(json, ctx), ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        double distance = ctx.world().distanceToNpc();
        return !Double.isNaN(distance) && comparison.test(distance);
    }

    @Override
    public String describe() {
        return "Distance to NPC " + comparison.describe();
    }
}
