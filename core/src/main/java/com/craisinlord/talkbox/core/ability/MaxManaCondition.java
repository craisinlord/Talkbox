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

public record MaxManaCondition(MagicSystem system, Comparison comparison) implements Condition {
    public MaxManaCondition {
        Objects.requireNonNull(system, "system");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static MaxManaCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx).deepCopy();
        obj.remove("type");
        if (!JsonFields.has(obj, "mod")) {
            throw ctx.fail("Missing \"mod\"; use irons_spellbooks or ars_nouveau");
        }
        String mod = JsonFields.optString(obj, "mod", null, ctx);
        MagicSystem system = MagicSystem.parse(mod, ctx.at("mod"));
        obj.remove("mod");
        Comparison comparison = Comparison.parse(obj, ctx);
        system.noteInactive(ctx);
        return new MaxManaCondition(system, comparison);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test(AbilityQueries.GLOBAL.maxMana(system, ctx.playerId()));
    }

    @Override
    public String describe() {
        return "Requires " + system.displayName() + " max mana " + comparison.describe();
    }
}
