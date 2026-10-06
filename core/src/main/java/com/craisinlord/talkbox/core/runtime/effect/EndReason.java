package com.craisinlord.talkbox.core.runtime.effect;

public enum EndReason {
    FINISHED,
    CLOSED_BY_PLAYER,
    ENDED_BY_ACTION,
    REPLACED,
    STOPPED,
    ERROR,
    LOOP_GUARD;

    public boolean isError() {
        return this == ERROR || this == LOOP_GUARD;
    }
}
