package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record HasItemCondition(ItemMatcher item, int count) implements Condition {
    public HasItemCondition {
        Objects.requireNonNull(item, "item");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }

    public static HasItemCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        ItemMatcher item = LogicJson.requireItem(obj, "item", ctx);
        return new HasItemCondition(item, JsonFields.optInt(obj, "count", 1, 1, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.world().countItems(item) >= count;
    }

    @Override
    public String describe() {
        return "Requires " + count + " × " + item;
    }
}
