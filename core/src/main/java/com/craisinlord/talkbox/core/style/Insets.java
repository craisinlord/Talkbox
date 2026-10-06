package com.craisinlord.talkbox.core.style;

public record Insets(int left, int top, int right, int bottom) {
    public static final Insets ZERO = new Insets(0, 0, 0, 0);

    public Insets {
        if (left < 0 || top < 0 || right < 0 || bottom < 0) {
            throw new IllegalArgumentException("Insets must not be negative");
        }
    }

    public static Insets uniform(int value) {
        return new Insets(value, value, value, value);
    }

    public int horizontal() {
        return left + right;
    }

    public int vertical() {
        return top + bottom;
    }
}
