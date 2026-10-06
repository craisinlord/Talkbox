package com.craisinlord.talkbox.core.style;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import java.util.Map;
import java.util.Objects;

public record SpeakerDefinition(
        TbId id,
        TextSource displayName,
        ColorSpec nameColor,
        TbId font,
        VoiceProfile voice,
        Map<String, VoiceProfile> moodVoices,
        float textSpeed,
        TbId theme,
        Portraits portraits,
        Palette palette) {
    public static final int CURRENT_FORMAT = 1;
    public static final float UNSPECIFIED_TEXT_SPEED = 0f;

    public SpeakerDefinition {
        Objects.requireNonNull(id, "id");
        displayName = displayName == null ? TextSource.EMPTY : displayName;
        voice = voice == null ? VoiceProfile.SILENT : voice;
        moodVoices = moodVoices == null ? Map.of() : Map.copyOf(moodVoices);
        portraits = portraits == null ? Portraits.NONE : portraits;
        palette = palette == null ? Palette.EMPTY : palette;
        if (textSpeed < 0) {
            throw new IllegalArgumentException("textSpeed must not be negative");
        }
    }

    public static SpeakerDefinition minimal(TbId id, TextSource displayName) {
        return new SpeakerDefinition(id, displayName, null, null, null, null, UNSPECIFIED_TEXT_SPEED, null, null, null);
    }

    public VoiceProfile voiceFor(String mood) {
        if (mood == null) {
            return voice;
        }
        VoiceProfile moodVoice = moodVoices.get(mood);
        return moodVoice == null ? voice : moodVoice;
    }

    public float textSpeedOr(float fallback) {
        return textSpeed > 0 ? textSpeed : fallback;
    }

    public int nameColorOr(ColorResolver resolver, int fallback) {
        return nameColor == null ? fallback : nameColor.resolve(resolver, fallback);
    }
}
