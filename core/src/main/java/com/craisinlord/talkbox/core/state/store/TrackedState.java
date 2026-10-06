package com.craisinlord.talkbox.core.state.store;

public interface TrackedState {
    DirtyTracker dirty();

    SectionStore sections();

    default boolean isDirty() {
        return dirty().isDirty();
    }

    default void markDirty() {
        dirty().markDirty();
    }
}
