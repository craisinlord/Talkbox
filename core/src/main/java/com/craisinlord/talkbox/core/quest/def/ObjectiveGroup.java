package com.craisinlord.talkbox.core.quest.def;

import com.craisinlord.talkbox.core.content.TextSource;
import java.util.Objects;

public record ObjectiveGroup(String key, TextSource label, int need) {
    public ObjectiveGroup {
        Objects.requireNonNull(key, "key");
        label = label == null ? TextSource.EMPTY : label;
        if (need < 1) {
            throw new IllegalArgumentException("need must be >= 1");
        }
    }
}
