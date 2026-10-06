package com.craisinlord.talkbox.core.state.store;

import java.util.OptionalLong;

public final class NpcMemory {
    private final Runnable onChange;
    private final VariableStore variables;
    private int timesTalked;
    private OptionalLong lastTalk = OptionalLong.empty();

    NpcMemory(Runnable onChange) {
        this.onChange = onChange;
        this.variables = new VariableStore(onChange);
    }

    public int timesTalked() {
        return timesTalked;
    }

    public OptionalLong lastTalk() {
        return lastTalk;
    }

    public VariableStore variables() {
        return variables;
    }

    public void recordTalk(long gameTime) {
        if (timesTalked < Integer.MAX_VALUE) {
            timesTalked++;
        }
        lastTalk = OptionalLong.of(gameTime);
        onChange.run();
    }

    public void restore(int timesTalked, OptionalLong lastTalk) {
        if (timesTalked < 0) {
            throw new IllegalArgumentException("timesTalked must not be negative but was " + timesTalked);
        }
        this.timesTalked = timesTalked;
        this.lastTalk = lastTalk;
        onChange.run();
    }

    public boolean isEmpty() {
        return timesTalked == 0 && lastTalk.isEmpty() && variables.isEmpty();
    }
}
