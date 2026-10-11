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
import java.util.List;
import java.util.stream.Collectors;

public record DimensionCondition(List<TbId> dimensions) implements Condition {
    public DimensionCondition {
        dimensions = List.copyOf(dimensions);
        if (dimensions.isEmpty()) {
            throw new IllegalArgumentException("dimensions must not be empty");
        }
    }

    public static DimensionCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new DimensionCondition(LogicJson.requireIds(obj, "dimension", ContextRefs.MINECRAFT, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return dimensions.contains(ctx.world().dimension());
    }

    @Override
    public String describe() {
        return "In dimension " + dimensions.stream().map(TbId::toString).collect(Collectors.joining(" or "));
    }
}
