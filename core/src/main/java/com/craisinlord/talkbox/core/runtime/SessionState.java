package com.craisinlord.talkbox.core.runtime;

public enum SessionState {
    RUNNING,
    AWAITING_ADVANCE,
    AWAITING_CHOICE,
    AWAITING_INPUT,
    AWAITING_HAND_IN,
    WAITING,
    IN_TRADE,
    IN_SEQUENCE,
    ENDED;
}
