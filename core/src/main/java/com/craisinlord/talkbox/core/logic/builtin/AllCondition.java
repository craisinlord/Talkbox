package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import java.util.List;

public record AllCondition(List<Condition> children) implements Condition {
    public AllCondition {
        children = List.copyOf(children);
    }

    public static AllCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        return new AllCondition(ConditionLists.parse(json, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        for (Condition child : children) {
            if (!child.test(ctx)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int specificity() {
        int total = 0;
        for (Condition child : children) {
            total += child.specificity();
        }
        return total;
    }

    @Override
    public String describe() {
        return children.isEmpty() ? "Always" : ConditionLists.describe(children, " and ");
    }
}
