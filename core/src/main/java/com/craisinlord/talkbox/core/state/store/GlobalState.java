package com.craisinlord.talkbox.core.state.store;

public final class GlobalState implements TrackedState {
    private final DirtyTracker dirty = new DirtyTracker();
    private final VariableStore variables = new VariableStore(dirty::markDirty);
    private final SectionStore sections = new SectionStore(dirty::markDirty);

    @Override
    public DirtyTracker dirty() {
        return dirty;
    }

    @Override
    public SectionStore sections() {
        return sections;
    }

    public VariableStore variables() {
        return variables;
    }

    public void reset() {
        variables.clear();
        sections.clear();
        dirty.markDirty();
    }

    public boolean resetSection(String key) {
        return sections.reset(key);
    }
}
