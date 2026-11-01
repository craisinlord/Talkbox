package com.craisinlord.talkbox.compat.kubejs;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;

public final class TalkboxKubeJS {
    private static boolean setUp;

    private TalkboxKubeJS() {}

    public static synchronized void setup() {
        if (setUp) {
            return;
        }
        setUp = true;
        TalkboxEvents.GLOBAL.register(new KubeEventBridge());
        if (TalkboxBootstrap.isFrozen()) {
            Talkbox.LOGGER.warn("Talkbox registries froze before KubeJS startup scripts could register logic");
            return;
        }
        if (TalkboxKubeEvents.REGISTER_LOGIC.hasListeners()) {
            TalkboxKubeEvents.REGISTER_LOGIC.post(new RegisterLogicEvent());
        }
    }
}
