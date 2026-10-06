package com.craisinlord.talkbox.core.text;

import java.util.Objects;

public record TextValue(String tag, String text, String key) {
    public static final int MAX_VALUES = 32;
    public static final int MAX_TAG_CHARS = 256;
    public static final int MAX_TEXT_CHARS = 512;
    public static final int MAX_KEY_CHARS = 256;

    public TextValue {
        Objects.requireNonNull(tag, "tag");
        Objects.requireNonNull(text, "text");
        key = key == null || key.isEmpty() ? null : key;
        if (tag.isEmpty() || tag.length() > MAX_TAG_CHARS) {
            throw new IllegalArgumentException("Value tag of " + tag.length() + " characters");
        }
        if (text.length() > MAX_TEXT_CHARS) {
            throw new IllegalArgumentException("Value text of " + text.length() + " characters");
        }
        if (key != null && key.length() > MAX_KEY_CHARS) {
            throw new IllegalArgumentException("Value key of " + key.length() + " characters");
        }
    }

    public Localized localized() {
        return new Localized(text, key);
    }
}
