package com.craisinlord.talkbox.core.style;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;

public record Palette(Map<String, Integer> colors) {
    public static final Palette EMPTY = new Palette(Map.of());

    public Palette {
        Objects.requireNonNull(colors, "colors");
        for (String token : colors.keySet()) {
            if (!isValidToken(token)) {
                throw new IllegalArgumentException("Invalid palette token '" + token + "'");
            }
        }
        colors = Map.copyOf(colors);
    }

    public static Palette of(Map<String, Integer> colors) {
        return colors.isEmpty() ? EMPTY : new Palette(colors);
    }

    public OptionalInt find(String token) {
        Integer color = colors.get(token);
        return color == null ? OptionalInt.empty() : OptionalInt.of(color);
    }

    public boolean isEmpty() {
        return colors.isEmpty();
    }

    public Palette overlay(Palette child) {
        if (child.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return child;
        }
        Map<String, Integer> merged = new LinkedHashMap<>(colors);
        merged.putAll(child.colors);
        return new Palette(merged);
    }

    public static boolean isValidToken(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.')) {
                return false;
            }
        }
        return true;
    }
}
