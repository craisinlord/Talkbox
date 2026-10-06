package com.craisinlord.talkbox.core.style;

import java.util.List;
import java.util.Objects;

public record ThemeDecoration(Panel picture, int room, int minWidth) {
    public static final int DEFAULT_MIN_WIDTH = 240;
    public static final ThemeDecoration NONE = new ThemeDecoration(new LayeredPanel(Insets.ZERO, List.of()), 0, DEFAULT_MIN_WIDTH);

    public ThemeDecoration {
        Objects.requireNonNull(picture, "picture");
        if (room < 0) {
            throw new IllegalArgumentException("room must not be negative");
        }
        if (minWidth <= 0) {
            throw new IllegalArgumentException("minWidth must be positive");
        }
    }

    public boolean shown(float boxWidth) {
        return boxWidth >= minWidth && !picture.layers().isEmpty();
    }
}
