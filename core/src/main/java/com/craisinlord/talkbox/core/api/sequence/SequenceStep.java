package com.craisinlord.talkbox.core.api.sequence;

@FunctionalInterface
public interface SequenceStep {
    void start(SequenceStepContext context);

    default double durationSeconds() {
        return 0.0;
    }

    default boolean waits() {
        return false;
    }

    default void tick(SequenceStepContext context) {}

    default boolean isFinished(SequenceStepContext context) {
        return true;
    }

    default void skipped(SequenceStepContext context) {}

    default void cancelled(SequenceStepContext context) {}
}
