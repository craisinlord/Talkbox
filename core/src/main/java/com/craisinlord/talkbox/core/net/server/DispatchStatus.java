package com.craisinlord.talkbox.core.net.server;

public enum DispatchStatus {
    ACCEPTED,
    MALFORMED,
    RATE_LIMITED,
    PROTOCOL_MISMATCH,
    NOT_HANDSHAKEN,
    SEQUENCE_REJECTED,
    HANDLER_FAILED;

    public boolean accepted() {
        return this == ACCEPTED;
    }

    public boolean shouldDisconnect() {
        return this == PROTOCOL_MISMATCH;
    }
}
