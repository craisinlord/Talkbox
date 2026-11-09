package com.craisinlord.talkbox.core.api.event;

import java.util.Locale;

public enum QuestChangeKind {
    STARTED,
    STAGE_CHANGED,
    OBJECTIVE_PROGRESSED,
    COMPLETED,
    TURNED_IN,
    FAILED,
    RESET,
    ABANDONED;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
