package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.ClientPlatform;

final class LineVoice {
    static final int MAX_WAIT_MS = 120_000;

    private static final long NOT_SET = Long.MIN_VALUE;

    private final ClientPlatform platform;
    private boolean started;
    private boolean speaking;
    private long startedAtMs;
    private long endedAtMs = NOT_SET;

    LineVoice(ClientPlatform platform) {
        this.platform = platform;
    }

    void play(TbId clip, float volume, long nowMs) {
        stop();
        if (clip == null || volume <= 0f) {
            return;
        }
        platform.playVoice(clip, volume);
        started = true;
        speaking = true;
        startedAtMs = nowMs;
    }

    void stop() {
        if (started) {
            platform.stopVoice();
        }
        started = false;
        speaking = false;
        endedAtMs = NOT_SET;
    }

    void tick(long nowMs) {
        if (speaking && (!platform.isVoicePlaying() || nowMs - startedAtMs >= MAX_WAIT_MS)) {
            speaking = false;
            endedAtMs = nowMs;
        }
    }

    boolean silentFor(long millis, long nowMs) {
        return !speaking && (endedAtMs == NOT_SET || nowMs - endedAtMs >= millis);
    }
}
