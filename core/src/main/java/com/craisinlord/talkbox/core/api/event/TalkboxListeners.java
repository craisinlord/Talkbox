package com.craisinlord.talkbox.core.api.event;

import com.craisinlord.talkbox.core.integration.TalkboxEvents;

public final class TalkboxListeners {
    private TalkboxListeners() {}

    public static void add(TalkboxListener listener) {
        TalkboxEvents.GLOBAL.register(listener);
    }

    public static void remove(TalkboxListener listener) {
        TalkboxEvents.GLOBAL.unregister(listener);
    }
}
