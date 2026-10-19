package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.platform.NpcHandle;

public final class BarkKeys {
    private BarkKeys() {}

    public static String key(NpcHandle handle) {
        return handle.kind().name() + "|" + handle.npc() + "|" + handle.handle();
    }
}
