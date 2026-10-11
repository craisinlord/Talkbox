package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record StatisticCondition(TbId statType, TbId stat, Comparison comparison) implements Condition {
    public static final TbId CUSTOM = TbId.of(ContextRefs.MINECRAFT, "custom");

    public StatisticCondition {
        Objects.requireNonNull(statType, "statType");
        Objects.requireNonNull(stat, "stat");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static StatisticCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        TbId statType = JsonFields.has(obj, "stat_type") ? JsonFields.requireId(obj, "stat_type", ContextRefs.MINECRAFT, ctx) : CUSTOM;
        TbId stat = JsonFields.requireId(obj, "stat", ContextRefs.MINECRAFT, ctx);
        return new StatisticCondition(statType, stat, Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return comparison.test(ctx.world().statistic(statType, stat));
    }

    @Override
    public String describe() {
        return "Statistic " + statType + "/" + stat + " " + comparison.describe();
    }
}
