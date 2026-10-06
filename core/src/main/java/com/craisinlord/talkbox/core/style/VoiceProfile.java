package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;

public record VoiceProfile(
        List<TbId> sounds,
        float pitch,
        float variance,
        int minIntervalMs,
        boolean skipPunctuation,
        boolean perWordPitch,
        TbId endSound,
        float volume) {
    public static final float MIN_PITCH = 0.5f;
    public static final float MAX_PITCH = 2.0f;
    public static final float DEFAULT_PITCH = 1.0f;
    public static final float DEFAULT_VARIANCE = 0f;
    public static final float MAX_VARIANCE = 2f;
    public static final int DEFAULT_MIN_INTERVAL_MS = 60;
    public static final int MAX_MIN_INTERVAL_MS = 10_000;
    public static final float DEFAULT_VOLUME = 1.0f;
    public static final float MAX_VOLUME = 4f;
    public static final VoiceProfile SILENT = new VoiceProfile(
            List.of(), DEFAULT_PITCH, DEFAULT_VARIANCE, DEFAULT_MIN_INTERVAL_MS, true, false, null, DEFAULT_VOLUME);

    public VoiceProfile {
        sounds = sounds == null ? List.of() : List.copyOf(sounds);
        if (pitch <= 0) {
            throw new IllegalArgumentException("pitch must be positive");
        }
        if (variance < 0 || minIntervalMs < 0 || volume < 0) {
            throw new IllegalArgumentException("variance, interval and volume must not be negative");
        }
    }

    public boolean isSilent() {
        return sounds.isEmpty();
    }
}
