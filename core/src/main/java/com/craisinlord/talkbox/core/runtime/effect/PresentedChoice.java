package com.craisinlord.talkbox.core.runtime.effect;

import com.craisinlord.talkbox.core.content.TextSource;
import java.util.Objects;

public record PresentedChoice(String key, TextSource text, boolean locked, TextSource lockedHint, boolean dimmed) {
    public PresentedChoice {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(text, "text");
        lockedHint = lockedHint == null ? TextSource.EMPTY : lockedHint;
    }

    public boolean selectable() {
        return !locked;
    }
}
