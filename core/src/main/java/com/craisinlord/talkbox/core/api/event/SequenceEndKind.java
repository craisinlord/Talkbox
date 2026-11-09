package com.craisinlord.talkbox.core.api.event;

import java.util.Locale;

public enum SequenceEndKind {
    FINISHED,
    SKIPPED,
    CANCELLED,
    ERROR;

    public String key() {
        return name().toLowerCase(Locale.ROOT);
    }
}
