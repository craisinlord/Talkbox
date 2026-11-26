package com.craisinlord.talkbox.core.world;

import java.util.Objects;

public record ItemTake(ItemMatcher matcher, int count) {
    public ItemTake {
        Objects.requireNonNull(matcher, "matcher");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }
}
