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

public record KilledCondition(TbId entity, int count, boolean tag) implements Condition {
    public KilledCondition {
        Objects.requireNonNull(entity, "entity");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }

    public KilledCondition(TbId entity, int count) {
        this(entity, count, false);
    }

    public static KilledCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String text = JsonFields.requireToken(obj, "entity", ctx);
        boolean tag = text.startsWith("#");
        TbId entity = JsonFields.parseId(tag ? text.substring(1) : text, ContextRefs.MINECRAFT, ctx.at("entity"));
        return new KilledCondition(entity, JsonFields.optInt(obj, "count", 1, 1, ctx), tag);
    }

    @Override
    public boolean test(EvalContext ctx) {
        return (tag ? ctx.world().killCountForTag(entity) : ctx.world().killCount(entity)) >= count;
    }

    @Override
    public String describe() {
        return "Requires killing " + count + " × " + (tag ? "#" : "") + entity;
    }
}
