package com.craisinlord.talkbox.core.present.effect;

@FunctionalInterface
public interface RevealTimes {
    long ALREADY_REVEALED = Long.MIN_VALUE;
    RevealTimes INSTANT = charIndex -> ALREADY_REVEALED;

    long revealTimeMs(int charIndex);

    static RevealTimes uniform(long startMs, long msPerChar) {
        return charIndex -> startMs + charIndex * msPerChar;
    }
}
