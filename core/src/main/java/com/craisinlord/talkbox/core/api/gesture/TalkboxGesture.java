package com.craisinlord.talkbox.core.api.gesture;

import java.util.Objects;

public final class TalkboxGesture {
    private static final float MIN_SECONDS = 0.05f;
    private static final float MAX_SECONDS = 60f;
    private static final float FADE_IN = 0.25f;
    private static final float FADE_OUT = 0.35f;

    private final float seconds;
    private final float fadeIn;
    private final float fadeOut;
    private final GestureMotion motion;

    private TalkboxGesture(float seconds, float fadeIn, float fadeOut, GestureMotion motion) {
        this.seconds = seconds;
        this.fadeIn = fadeIn;
        this.fadeOut = fadeOut;
        this.motion = motion;
    }

    public static TalkboxGesture of(float seconds, GestureMotion motion) {
        Objects.requireNonNull(motion, "motion");
        if (!(seconds >= MIN_SECONDS && seconds <= MAX_SECONDS)) {
            throw new IllegalArgumentException("A gesture lasts " + MIN_SECONDS + " to " + MAX_SECONDS + " seconds, not " + seconds);
        }
        return new TalkboxGesture(seconds, Math.min(FADE_IN, seconds / 3f), Math.min(FADE_OUT, seconds / 3f), motion);
    }

    public TalkboxGesture withFades(float fadeInSeconds, float fadeOutSeconds) {
        if (!(fadeInSeconds >= 0f && fadeOutSeconds >= 0f && fadeInSeconds + fadeOutSeconds <= seconds)) {
            throw new IllegalArgumentException("The fades of a gesture must fit into its " + seconds + " seconds");
        }
        return new TalkboxGesture(seconds, fadeInSeconds, fadeOutSeconds, motion);
    }

    public float seconds() {
        return seconds;
    }

    public float fadeInSeconds() {
        return fadeIn;
    }

    public float fadeOutSeconds() {
        return fadeOut;
    }

    public GestureMotion motion() {
        return motion;
    }
}
