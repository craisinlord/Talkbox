package com.craisinlord.talkbox.core.client.conversation;

import java.util.Objects;

public record InputView(String prompt, int maxLength) {
    public InputView {
        Objects.requireNonNull(prompt, "prompt");
    }

    public String clamp(String text) {
        if (text == null) {
            return "";
        }
        if (text.codePointCount(0, text.length()) <= maxLength) {
            return text;
        }
        return text.substring(0, text.offsetByCodePoints(0, maxLength));
    }
}
