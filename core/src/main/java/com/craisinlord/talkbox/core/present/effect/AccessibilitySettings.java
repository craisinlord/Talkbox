package com.craisinlord.talkbox.core.present.effect;

public record AccessibilitySettings(
        boolean reduceMotion,
        float effectAmplitudeScale,
        boolean highContrast,
        float textScale) {
    public static final float MIN_TEXT_SCALE = 0.5f;
    public static final float MAX_TEXT_SCALE = 4f;
    public static final float MAX_AMPLITUDE_SCALE = 4f;
    public static final AccessibilitySettings DEFAULT = new AccessibilitySettings(false, 1f, false, 1f);

    public AccessibilitySettings {
        if (Float.isNaN(effectAmplitudeScale) || Float.isNaN(textScale)) {
            throw new IllegalArgumentException("Accessibility scales must be numbers");
        }
        effectAmplitudeScale = Math.max(0f, Math.min(MAX_AMPLITUDE_SCALE, effectAmplitudeScale));
        textScale = Math.max(MIN_TEXT_SCALE, Math.min(MAX_TEXT_SCALE, textScale));
    }

    public AccessibilitySettings withReduceMotion(boolean value) {
        return new AccessibilitySettings(value, effectAmplitudeScale, highContrast, textScale);
    }

    public AccessibilitySettings withEffectAmplitudeScale(float value) {
        return new AccessibilitySettings(reduceMotion, value, highContrast, textScale);
    }

    public AccessibilitySettings withHighContrast(boolean value) {
        return new AccessibilitySettings(reduceMotion, effectAmplitudeScale, value, textScale);
    }

    public AccessibilitySettings withTextScale(float value) {
        return new AccessibilitySettings(reduceMotion, effectAmplitudeScale, highContrast, value);
    }

    public int color(int argb) {
        return highContrast ? ColorMath.highContrast(argb) : argb;
    }

    public float motionAmplitude() {
        return reduceMotion ? 0f : effectAmplitudeScale;
    }
}
