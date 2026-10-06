package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;

public enum FrameKind {
    MESSAGE(0),
    CHUNK(1);

    private final int tag;

    FrameKind(int tag) {
        this.tag = tag;
    }

    public int tag() {
        return tag;
    }

    public static FrameKind of(byte[] frame) throws MalformedMessageException {
        if (frame == null || frame.length == 0) {
            throw new MalformedMessageException("Empty frame");
        }
        int tag = frame[0] & 0xFF;
        for (FrameKind kind : values()) {
            if (kind.tag == tag) {
                return kind;
            }
        }
        throw new MalformedMessageException("Unknown frame kind " + tag);
    }
}
