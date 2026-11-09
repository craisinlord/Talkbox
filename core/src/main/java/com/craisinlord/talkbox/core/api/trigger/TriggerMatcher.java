package com.craisinlord.talkbox.core.api.trigger;

@FunctionalInterface
public interface TriggerMatcher {
    boolean matches(Object payload);

    default int specificity() {
        return 1;
    }
}
