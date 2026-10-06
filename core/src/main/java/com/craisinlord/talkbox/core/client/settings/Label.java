package com.craisinlord.talkbox.core.client.settings;

import java.util.Objects;

public record Label(String key, String fallback) {
    public Label {
        Objects.requireNonNull(fallback, "fallback");
    }

    public static Label of(String key, String fallback) {
        return new Label(Objects.requireNonNull(key, "key"), fallback);
    }

    public static Label literal(String text) {
        return new Label(null, text);
    }

    public boolean isLiteral() {
        return key == null;
    }
}
