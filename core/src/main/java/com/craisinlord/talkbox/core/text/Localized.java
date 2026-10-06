package com.craisinlord.talkbox.core.text;

import java.util.Objects;
import java.util.function.BinaryOperator;

public record Localized(String text, String key) {
    public static final Localized EMPTY = new Localized("", null);

    public Localized {
        Objects.requireNonNull(text, "text");
        key = key == null || key.isEmpty() ? null : key;
    }

    public static Localized plain(String text) {
        return new Localized(text, null);
    }

    public boolean isTranslated() {
        return key != null;
    }

    public String resolve(BinaryOperator<String> translator) {
        return resolve(translator, key, text);
    }

    public static String resolve(BinaryOperator<String> translator, String key, String text) {
        if (key == null || key.isEmpty()) {
            return text;
        }
        String fallback = text == null || text.isEmpty() ? key : text;
        String value = translator.apply(key, fallback);
        return value == null ? fallback : value;
    }

    public static String clip(String text, int maxChars) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxChars) {
            return text;
        }
        int end = maxChars;
        if (end > 0 && Character.isHighSurrogate(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(0, end);
    }

    public static String clipKey(String key, int maxChars) {
        return key == null || key.isEmpty() || key.length() > maxChars ? null : key;
    }
}
