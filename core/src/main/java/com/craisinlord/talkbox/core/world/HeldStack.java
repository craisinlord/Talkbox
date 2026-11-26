package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Set;

public record HeldStack(TbId item, Set<TbId> tags, int count) {
    public HeldStack {
        Objects.requireNonNull(item, "item");
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        count = Math.max(0, count);
    }
}
