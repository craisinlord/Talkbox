package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.text.StyledText;
import java.util.Objects;

public record ChoiceView(int index, String key, StyledText text, boolean locked, String lockedHint, boolean dimmed) {
    public ChoiceView {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
    }

    public String plainText() {
        return text.text();
    }

    public int number() {
        return index + 1;
    }

    public boolean selectable() {
        return !locked;
    }
}
