package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record ItemStackSpec(TbId item, int count, String components) {
    public ItemStackSpec {
        Objects.requireNonNull(item, "item");
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }

    public static ItemStackSpec of(TbId item, int count) {
        return new ItemStackSpec(item, count, null);
    }
}
