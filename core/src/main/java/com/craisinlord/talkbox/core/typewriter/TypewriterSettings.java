package com.craisinlord.talkbox.core.typewriter;

import com.craisinlord.talkbox.core.markup.PauseValues;

import java.util.Objects;

public record TypewriterSettings(
        double charsPerSecond,
        double speedMultiplier,
        PunctuationPauses punctuation,
        PauseValues namedPauses) {

    public static final double DEFAULT_CHARS_PER_SECOND = 40;
    public static final double INSTANT = Double.POSITIVE_INFINITY;
    public static final TypewriterSettings DEFAULT =
            new TypewriterSettings(DEFAULT_CHARS_PER_SECOND, 1.0, PunctuationPauses.DEFAULT, PauseValues.DEFAULT);

    public TypewriterSettings {
        if (!(charsPerSecond > 0) || Double.isInfinite(charsPerSecond)) {
            throw new IllegalArgumentException("charsPerSecond must be a positive finite number, got " + charsPerSecond);
        }
        if (!(speedMultiplier > 0)) {
            throw new IllegalArgumentException("speedMultiplier must be positive (or INSTANT), got " + speedMultiplier);
        }
        Objects.requireNonNull(punctuation, "punctuation");
        Objects.requireNonNull(namedPauses, "namedPauses");
    }

    public boolean isInstant() {
        return speedMultiplier == INSTANT;
    }

    public TypewriterSettings withCharsPerSecond(double value) {
        return new TypewriterSettings(value, speedMultiplier, punctuation, namedPauses);
    }

    public TypewriterSettings withSpeedMultiplier(double value) {
        return new TypewriterSettings(charsPerSecond, value, punctuation, namedPauses);
    }

    public TypewriterSettings instant() {
        return withSpeedMultiplier(INSTANT);
    }

    public TypewriterSettings withPunctuation(PunctuationPauses value) {
        return new TypewriterSettings(charsPerSecond, speedMultiplier, value, namedPauses);
    }

    public TypewriterSettings withNamedPauses(PauseValues value) {
        return new TypewriterSettings(charsPerSecond, speedMultiplier, punctuation, value);
    }
}
