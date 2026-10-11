package com.craisinlord.talkbox.core.logic;

@FunctionalInterface
public interface Condition {
    Condition ALWAYS = ctx -> true;
    Condition NEVER = ctx -> false;

    boolean test(EvalContext ctx);

    default int specificity() {
        return 1;
    }

    default String describe() {
        return getClass().getSimpleName();
    }
}
