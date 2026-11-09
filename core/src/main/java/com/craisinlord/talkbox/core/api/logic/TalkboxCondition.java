package com.craisinlord.talkbox.core.api.logic;

@FunctionalInterface
public interface TalkboxCondition {
    boolean test(TalkboxContext context);

    default String describe() {
        return getClass().getSimpleName();
    }
}
