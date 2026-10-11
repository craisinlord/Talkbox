package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import java.util.List;

public record AnyCondition(List<Condition> children) implements Condition {
    public AnyCondition {
        children = List.copyOf(children);
    }

    public static AnyCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        return new AnyCondition(ConditionLists.parse(json, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        for (Condition child : children) {
            if (child.test(ctx)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int specificity() {
        int max = 0;
        for (Condition child : children) {
            max = Math.max(max, child.specificity());
        }
        return max;
    }

    @Override
    public String describe() {
        return children.isEmpty() ? "Never" : ConditionLists.describe(children, " or ");
    }
}
