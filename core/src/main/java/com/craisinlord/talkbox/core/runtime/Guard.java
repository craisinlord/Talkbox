package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;

final class Guard {
    record Outcome(boolean passed, String error) {}

    private static final Outcome PASS = new Outcome(true, null);
    private static final Outcome FAIL = new Outcome(false, null);

    private Guard() {}

    static Outcome test(Condition condition, EvalContext ctx) {
        if (condition == null || condition == Condition.ALWAYS) {
            return PASS;
        }
        try {
            return condition.test(ctx) ? PASS : FAIL;
        } catch (RuntimeException e) {
            return new Outcome(false, describeError(e));
        }
    }

    static String describe(Condition condition) {
        if (condition == null || condition == Condition.ALWAYS) {
            return "always";
        }
        if (condition == Condition.NEVER) {
            return "never";
        }
        try {
            return condition.describe();
        } catch (RuntimeException e) {
            return condition.getClass().getSimpleName();
        }
    }

    static String describe(Action action) {
        try {
            return action.describe();
        } catch (RuntimeException e) {
            return action.getClass().getSimpleName();
        }
    }

    static String describe(ActionResult result) {
        if (result instanceof ActionResult.WaitTicks wait) {
            return "wait " + wait.ticks() + "t";
        }
        if (result instanceof ActionResult.AwaitEvent await) {
            return "await " + await.event() + (await.timeoutTicks() > 0 ? " timeout " + await.timeoutTicks() + "t" : "");
        }
        if (result instanceof ActionResult.EndConversation) {
            return "end";
        }
        return "done";
    }

    static String describe(Target target) {
        return target == null ? "(end of path)" : target.toString();
    }

    static String describeError(Throwable error) {
        String message = error.getMessage();
        return error.getClass().getSimpleName() + (message == null || message.isEmpty() ? "" : ": " + message);
    }
}
