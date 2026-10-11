package com.craisinlord.talkbox.core.logic;

@FunctionalInterface
public interface Action {
    ActionResult execute(ActionContext ctx);

    default String describe() {
        return getClass().getSimpleName();
    }
}
