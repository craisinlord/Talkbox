package com.craisinlord.talkbox.core.quest.engine;

public enum Availability {
    AVAILABLE,
    UNKNOWN_QUEST,
    IN_PROGRESS,
    DONE,
    ON_COOLDOWN,
    FAILED,
    LOCKED;

    public boolean canStart() {
        return this == AVAILABLE;
    }
}
