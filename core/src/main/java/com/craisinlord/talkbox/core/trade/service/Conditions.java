package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;

final class Conditions {
    private Conditions() {}

    static boolean passes(Condition condition, EvalContext ctx) {
        if (condition == null) {
            return true;
        }
        try {
            return condition.test(ctx);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
