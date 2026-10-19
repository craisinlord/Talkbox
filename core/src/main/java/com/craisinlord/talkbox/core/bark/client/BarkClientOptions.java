package com.craisinlord.talkbox.core.bark.client;

public record BarkClientOptions(
        int maxActive,
        double speedFactor,
        int fadeInMs,
        int fadeOutMs,
        int scaleInMs,
        float startScale,
        int minHoldMs,
        float maxWidth,
        float padding,
        float shoutScale,
        float whisperScale,
        float voiceVolume,
        float whisperVolume,
        int lateBlipToleranceMs) {
    public static final BarkClientOptions DEFAULT = new BarkClientOptions(
            8, 1.5, 150, 300, 160, 0.6f, 1_200, 150f, 4f, 1.25f, 0.85f, 0.6f, 0.5f, 120);

    public BarkClientOptions {
        maxActive = Math.max(1, maxActive);
        speedFactor = speedFactor > 0 && !Double.isInfinite(speedFactor) ? speedFactor : 1.0;
        fadeInMs = Math.max(0, fadeInMs);
        fadeOutMs = Math.max(0, fadeOutMs);
        scaleInMs = Math.max(0, scaleInMs);
        startScale = Float.isNaN(startScale) ? 1f : Math.max(0f, Math.min(1f, startScale));
        minHoldMs = Math.max(0, minHoldMs);
        maxWidth = Float.isNaN(maxWidth) ? 0f : Math.max(0f, maxWidth);
        padding = Float.isNaN(padding) ? 0f : Math.max(0f, padding);
        shoutScale = shoutScale > 0 ? shoutScale : 1f;
        whisperScale = whisperScale > 0 ? whisperScale : 1f;
        voiceVolume = Float.isNaN(voiceVolume) ? 1f : Math.max(0f, voiceVolume);
        whisperVolume = Float.isNaN(whisperVolume) ? 1f : Math.max(0f, whisperVolume);
        lateBlipToleranceMs = Math.max(0, lateBlipToleranceMs);
    }
}
