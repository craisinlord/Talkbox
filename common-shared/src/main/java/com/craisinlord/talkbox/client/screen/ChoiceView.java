package com.craisinlord.talkbox.client.screen;

import java.util.Objects;

public record ChoiceView(String text, boolean locked, boolean dimmed, String lockedReason) {
    public ChoiceView {
        Objects.requireNonNull(text, "text");
    }

    public boolean hasLockedReason() {
        return locked && lockedReason != null && !lockedReason.isEmpty();
    }
}
