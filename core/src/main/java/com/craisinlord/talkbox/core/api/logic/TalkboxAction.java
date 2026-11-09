package com.craisinlord.talkbox.core.api.logic;

@FunctionalInterface
public interface TalkboxAction {
    ActionOutcome run(TalkboxActionContext context);

    default String describe() {
        return getClass().getSimpleName();
    }
}
