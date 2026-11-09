package com.craisinlord.talkbox.core.api.logic;

@FunctionalInterface
public interface TalkboxObjective {
    int update(ObjectiveEvent event, int progress, int required, TalkboxContext context);

    default boolean readyForTurnIn(int required, TalkboxContext context) {
        return true;
    }

    default void onTurnIn(int required, TalkboxActionContext context) {}

    default String describe() {
        return getClass().getSimpleName();
    }
}
