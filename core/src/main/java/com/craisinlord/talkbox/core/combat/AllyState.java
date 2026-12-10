package com.craisinlord.talkbox.core.combat;

public enum AllyState {
    ALIVE,
    DOWNED,
    DEAD,
    MISSING;

    public boolean present() {
        return this == ALIVE || this == DOWNED;
    }
}
