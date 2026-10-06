package com.craisinlord.talkbox.core.present.effect;

import com.craisinlord.talkbox.core.style.ThemeDefinition.ContinueIndicator;
import com.craisinlord.talkbox.core.style.ThemeDefinition.IndicatorAnimation;
import com.craisinlord.talkbox.core.style.ThemeDefinition.Transition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.TransitionKind;

public final class ThemeAnimations {
    public static final float INDICATOR_BOB_PIXELS = 2f;
    public static final float SLIDE_DISTANCE_PIXELS = 16f;
    public static final float POP_START_SCALE = 0.85f;

    private ThemeAnimations() {}

    public static float indicatorOffsetY(ContinueIndicator indicator, long timeMs, AccessibilitySettings accessibility) {
        if (indicator.animation() != IndicatorAnimation.BOB || accessibility.reduceMotion()) {
            return 0f;
        }
        double phase = Math.floorMod(timeMs, indicator.periodMs()) / (double) indicator.periodMs();
        return (float) ((Math.sin(phase * Math.PI * 2.0) + 1.0) * 0.5 * INDICATOR_BOB_PIXELS
                * accessibility.effectAmplitudeScale());
    }

    public static boolean indicatorVisible(ContinueIndicator indicator, long timeMs, AccessibilitySettings accessibility) {
        if (indicator.animation() != IndicatorAnimation.BLINK || accessibility.reduceMotion()) {
            return true;
        }
        return Math.floorMod(timeMs, indicator.periodMs()) < indicator.periodMs() / 2;
    }

    public static float progress(Transition transition, long elapsedMs) {
        if (transition.kind() == TransitionKind.NONE || transition.durationMs() <= 0 || elapsedMs >= transition.durationMs()) {
            return 1f;
        }
        if (elapsedMs <= 0) {
            return 0f;
        }
        float linear = elapsedMs / (float) transition.durationMs();
        return linear * linear * (3f - 2f * linear);
    }

    public static float alpha(Transition transition, float progress) {
        return transition.kind() == TransitionKind.NONE ? 1f : clamp01(progress);
    }

    public static float offsetY(Transition transition, float progress, AccessibilitySettings accessibility) {
        if (transition.kind() != TransitionKind.SLIDE || accessibility.reduceMotion()) {
            return 0f;
        }
        return (1f - clamp01(progress)) * SLIDE_DISTANCE_PIXELS;
    }

    public static float scale(Transition transition, float progress, AccessibilitySettings accessibility) {
        if (transition.kind() != TransitionKind.POP || accessibility.reduceMotion()) {
            return 1f;
        }
        return POP_START_SCALE + (1f - POP_START_SCALE) * clamp01(progress);
    }

    private static float clamp01(float value) {
        return value < 0f ? 0f : Math.min(value, 1f);
    }
}
