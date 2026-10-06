package com.craisinlord.talkbox.core.net;

import java.util.Objects;

public record ProtocolCheck(boolean compatible, int remoteVersion, String reason) {
    public ProtocolCheck {
        Objects.requireNonNull(reason, "reason");
    }

    public static ProtocolCheck compatible(int remoteVersion) {
        return new ProtocolCheck(true, remoteVersion, "");
    }

    public static ProtocolCheck mismatch(int remoteVersion, String reason) {
        return new ProtocolCheck(false, remoteVersion, reason);
    }
}
