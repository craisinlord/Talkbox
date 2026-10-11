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

public record PredicateCondition(TbId predicate) implements Condition {
    public PredicateCondition {
        Objects.requireNonNull(predicate, "predicate");
    }

    public static PredicateCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new PredicateCondition(JsonFields.requireId(obj, "predicate", ContextRefs.MINECRAFT, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        return ctx.world().testPredicate(predicate);
    }

    @Override
    public String describe() {
        return "Predicate " + predicate;
    }
}
