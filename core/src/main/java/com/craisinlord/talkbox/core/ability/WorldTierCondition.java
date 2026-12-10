package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public record WorldTierCondition(Comparison comparison) implements Condition {
    public static final List<String> TIERS = List.of("haven", "frontier", "ascent", "summit", "pinnacle");

    public WorldTierCondition {
        Objects.requireNonNull(comparison, "comparison");
    }

    public static WorldTierCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx).deepCopy();
        obj.remove("type");
        for (Comparison.Operator operator : Comparison.Operator.values()) {
            JsonElement value = obj.get(operator.key());
            if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                obj.add(operator.key(), new JsonPrimitive(tier(value.getAsString(), ctx.at(operator.key()))));
            }
        }
        Comparison comparison = Comparison.parse(obj, ctx);
        if (!AbilityIntegrations.active(AbilityIntegrations.APOTHEOSIS)) {
            ctx.info("Apotheosis is not active, so this condition is always false");
        }
        return new WorldTierCondition(comparison);
    }

    public static int tier(String name, ParseContext ctx) throws ContentException {
        int index = TIERS.indexOf(name.trim().toLowerCase(Locale.ROOT));
        if (index < 0) {
            throw ctx.fail("Unknown world tier '" + name + "'; use " + String.join(", ", TIERS) + " or 1 to " + TIERS.size());
        }
        return index + 1;
    }

    @Override
    public boolean test(EvalContext ctx) {
        int tier = AbilityQueries.GLOBAL.worldTier(ctx.playerId());
        return tier > 0 && comparison.test((double) tier);
    }

    @Override
    public String describe() {
        return "Requires an Apotheosis world tier " + comparison.describe();
    }
}
