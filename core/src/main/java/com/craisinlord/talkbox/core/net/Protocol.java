package com.craisinlord.talkbox.core.net;

public final class Protocol {
    public static final int PROTOCOL_VERSION = 1;
    public static final int MIN_COMPATIBLE_VERSION = 1;
    public static final String CHANNEL_NAMESPACE = "talkbox";
    public static final String CHANNEL_PATH = "main";

    private Protocol() {
    }

    public static boolean isCompatible(int remoteVersion) {
        return remoteVersion >= MIN_COMPATIBLE_VERSION && remoteVersion <= PROTOCOL_VERSION;
    }

    public static ProtocolCheck check(int remoteVersion) {
        if (isCompatible(remoteVersion)) {
            return ProtocolCheck.compatible(remoteVersion);
        }
        return ProtocolCheck.mismatch(remoteVersion, mismatchReason(remoteVersion));
    }

    public static String mismatchReason(int remoteVersion) {
        String direction = remoteVersion > PROTOCOL_VERSION ? "newer" : "older";
        return "Talkbox version mismatch: local protocol " + PROTOCOL_VERSION
                + ", remote protocol " + remoteVersion + " (" + direction
                + "). Install a matching Talkbox version.";
    }
}
