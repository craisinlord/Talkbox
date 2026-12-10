package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record WaystoneCondition(String name, Comparison comparison) implements Condition {
    public WaystoneCondition {
        Objects.requireNonNull(comparison, "comparison");
        name = name == null || name.isBlank() ? null : name.trim();
    }

    public static WaystoneCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String name = JsonFields.optString(obj, "name", null, ctx);
        JsonObject rest = obj.deepCopy();
        rest.remove("name");
        rest.remove("type");
        Comparison comparison = Comparison.isPresent(rest) ? Comparison.parse(rest, ctx) : Comparison.atLeast(1);
        if (!AbilityIntegrations.active(AbilityIntegrations.WAYSTONES)) {
            ctx.info("Waystones is not active, so this condition is always false");
        }
        return new WaystoneCondition(name, comparison);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test((double) AbilityQueries.GLOBAL.activatedWaystones(ctx.playerId(), name));
    }

    @Override
    public String describe() {
        return "Requires activated waystones" + (name == null ? "" : " named '" + name + "'") + " " + comparison.describe();
    }
}
