package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.Expression;
import com.craisinlord.talkbox.core.logic.expr.ExpressionSyntaxException;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ExpressionCondition(Expression expression) implements Condition {
    public ExpressionCondition {
        Objects.requireNonNull(expression, "expression");
    }

    public static ExpressionCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            return new ExpressionCondition(compile(json.getAsString(), ctx));
        }
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String source = JsonFields.requireToken(obj, "expression", ctx);
        return new ExpressionCondition(compile(source, ctx.at("expression")));
    }

    public static Expression compile(String source, ParseContext ctx) throws ContentException {
        try {
            return Expression.compile(source.trim());
        } catch (ExpressionSyntaxException e) {
            throw ctx.fail("Invalid expression \"" + source.trim() + "\" at column " + e.column() + ": " + e.reason());
        }
    }

    @Override
    public boolean test(EvalContext ctx) {
        return expression.test(ctx);
    }

    @Override
    public int specificity() {
        return expression.topLevelTerms();
    }

    @Override
    public String describe() {
        return expression.source();
    }
}
