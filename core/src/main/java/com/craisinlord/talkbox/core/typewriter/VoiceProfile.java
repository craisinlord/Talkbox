package com.craisinlord.talkbox.core.typewriter;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record VoiceProfile(
        List<String> samples,
        float basePitch,
        float pitchVariance,
        int minIntervalMs,
        boolean skipSpaces,
        boolean skipPunctuation,
        PitchMode pitchMode,
        boolean deterministic,
        float volume,
        Optional<String> endSound) {

    public static final float MIN_PITCH = com.craisinlord.talkbox.core.style.VoiceProfile.MIN_PITCH;
    public static final float MAX_PITCH = com.craisinlord.talkbox.core.style.VoiceProfile.MAX_PITCH;
    public static final VoiceProfile SILENT = builder().build();

    public enum PitchMode {
        PER_BLIP,
        PER_WORD
    }

    public VoiceProfile {
        samples = List.copyOf(samples);
        Objects.requireNonNull(pitchMode, "pitchMode");
        Objects.requireNonNull(endSound, "endSound");
        if (!(basePitch > 0)) {
            throw new IllegalArgumentException("basePitch must be positive, got " + basePitch);
        }
        if (!(pitchVariance >= 0)) {
            throw new IllegalArgumentException("pitchVariance cannot be negative, got " + pitchVariance);
        }
        if (minIntervalMs < 0) {
            throw new IllegalArgumentException("minIntervalMs cannot be negative, got " + minIntervalMs);
        }
        if (!(volume >= 0)) {
            throw new IllegalArgumentException("volume cannot be negative, got " + volume);
        }
    }

    public static Builder builder(String... samples) {
        return new Builder().samples(samples);
    }

    public Builder toBuilder() {
        return new Builder()
                .samples(samples)
                .basePitch(basePitch)
                .pitchVariance(pitchVariance)
                .minIntervalMs(minIntervalMs)
                .skipSpaces(skipSpaces)
                .skipPunctuation(skipPunctuation)
                .pitchMode(pitchMode)
                .deterministic(deterministic)
                .volume(volume)
                .endSound(endSound.orElse(null));
    }

    public boolean isSilent() {
        return samples.isEmpty();
    }

    public static final class Builder {
        private List<String> samples = List.of();
        private float basePitch = com.craisinlord.talkbox.core.style.VoiceProfile.DEFAULT_PITCH;
        private float pitchVariance = 0.05f;
        private int minIntervalMs = com.craisinlord.talkbox.core.style.VoiceProfile.DEFAULT_MIN_INTERVAL_MS;
        private boolean skipSpaces = true;
        private boolean skipPunctuation = true;
        private PitchMode pitchMode = PitchMode.PER_BLIP;
        private boolean deterministic;
        private float volume = com.craisinlord.talkbox.core.style.VoiceProfile.DEFAULT_VOLUME;
        private String endSound;

        private Builder() {
        }

        public Builder samples(String... values) {
            return samples(Arrays.asList(values));
        }

        public Builder samples(List<String> values) {
            this.samples = List.copyOf(values);
            return this;
        }

        public Builder basePitch(float value) {
            this.basePitch = value;
            return this;
        }

        public Builder pitchVariance(float value) {
            this.pitchVariance = value;
            return this;
        }

        public Builder minIntervalMs(int value) {
            this.minIntervalMs = value;
            return this;
        }

        public Builder skipSpaces(boolean value) {
            this.skipSpaces = value;
            return this;
        }

        public Builder skipPunctuation(boolean value) {
            this.skipPunctuation = value;
            return this;
        }

        public Builder pitchMode(PitchMode value) {
            this.pitchMode = value;
            return this;
        }

        public Builder deterministic(boolean value) {
            this.deterministic = value;
            return this;
        }

        public Builder volume(float value) {
            this.volume = value;
            return this;
        }

        public Builder endSound(String value) {
            this.endSound = value;
            return this;
        }

        public VoiceProfile build() {
            return new VoiceProfile(samples, basePitch, pitchVariance, minIntervalMs, skipSpaces, skipPunctuation,
                    pitchMode, deterministic, volume, Optional.ofNullable(endSound));
        }
    }
}
