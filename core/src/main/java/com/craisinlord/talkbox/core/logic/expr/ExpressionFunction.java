package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.api.Value;

@FunctionalInterface
public interface ExpressionFunction {
    Value apply(EvalContext ctx, Value[] args);
}
