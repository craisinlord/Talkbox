package com.craisinlord.talkbox.core.client.content;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.typewriter.VoiceProfile;
import java.util.ArrayList;
import java.util.List;

public final class VoiceProfiles {
    private VoiceProfiles() {
    }

    public static VoiceProfile toTypewriter(com.craisinlord.talkbox.core.style.VoiceProfile voice) {
        if (voice == null) {
            return VoiceProfile.SILENT;
        }
        List<String> samples = new ArrayList<>(voice.sounds().size());
        for (TbId sound : voice.sounds()) {
            samples.add(sound.toString());
        }
        return VoiceProfile.builder()
                .samples(samples)
                .basePitch(voice.pitch())
                .pitchVariance(voice.variance())
                .minIntervalMs(voice.minIntervalMs())
                .skipSpaces(true)
                .skipPunctuation(voice.skipPunctuation())
                .pitchMode(voice.perWordPitch() ? VoiceProfile.PitchMode.PER_WORD : VoiceProfile.PitchMode.PER_BLIP)
                .volume(voice.volume())
                .endSound(voice.endSound() == null ? null : voice.endSound().toString())
                .build();
    }

    public static VoiceProfile withSample(VoiceProfile base, TbId sound) {
        return base.toBuilder().samples(sound.toString()).build();
    }
}
