package com.craisinlord.talkbox.core.net.server;

public enum GuardVerdict {
    ACCEPTED,
    NO_SESSION,
    FOREIGN_SESSION,
    NO_PROMPT,
    STALE,
    DUPLICATE,
    UNISSUED,
    WRONG_PROMPT;

    public boolean accepted() {
        return this == ACCEPTED;
    }
}
