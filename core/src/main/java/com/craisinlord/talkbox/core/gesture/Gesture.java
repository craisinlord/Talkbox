package com.craisinlord.talkbox.core.gesture;

import java.util.Objects;

public record Gesture(String name, int durationMillis, int fadeInMillis, int fadeOutMillis, Motion motion) {
    public interface Motion {
        void at(float seconds, GesturePose out);
    }

    public Gesture {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(motion, "motion");
        if (fadeInMillis < 1 || fadeOutMillis < 1 || durationMillis < fadeInMillis + fadeOutMillis) {
            throw new IllegalArgumentException("Gesture " + name + " is shorter than its fades");
        }
    }

    public Gesture named(String newName) {
        return new Gesture(newName, durationMillis, fadeInMillis, fadeOutMillis, motion);
    }

    public float weight(long elapsedMillis, long totalMillis) {
        if (elapsedMillis <= 0 || elapsedMillis >= totalMillis) {
            return 0f;
        }
        float in = ease(elapsedMillis / (float) fadeInMillis);
        float out = ease((totalMillis - elapsedMillis) / (float) fadeOutMillis);
        return Math.min(in, out);
    }

    public void sample(long elapsedMillis, long totalMillis, GesturePose out) {
        out.clear();
        float weight = weight(elapsedMillis, totalMillis);
        if (weight <= 0f) {
            return;
        }
        motion.at(elapsedMillis / 1000f, out);
        out.scale(weight);
    }

    static float ease(float progress) {
        float clamped = Math.max(0f, Math.min(1f, progress));
        return clamped * clamped * (3f - 2f * clamped);
    }
}
