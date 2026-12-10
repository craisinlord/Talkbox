package com.craisinlord.talkbox.core.ability;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record CurioCondition(TbId item, String slot) implements Condition {
    public CurioCondition {
        Objects.requireNonNull(item, "item");
        slot = slot == null || slot.isBlank() ? null : slot.trim();
    }

    public static CurioCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields fields = JsonFields.of(json, ctx, "type", "item", "slot");
        TbId item = JsonFields.parseId(fields.requireString("item"), "minecraft", fields.at("item"));
        String slot = fields.optString("slot", null);
        if (!AbilityIntegrations.active(AbilityIntegrations.CURIOS)) {
            ctx.info("Curios is not active, so this condition is always false");
        }
        fields.finish();
        return new CurioCondition(item, slot);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return AbilityQueries.GLOBAL.wearsCurio(ctx.playerId(), item, slot);
    }

    @Override
    public String describe() {
        return "Requires wearing " + item + " as a curio" + (slot == null ? "" : " in '" + slot + "'");
    }
}
