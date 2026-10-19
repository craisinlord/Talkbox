package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Set;

public record HeldItem(TbId item, Set<TbId> tags) {
    public HeldItem {
        Objects.requireNonNull(item, "item");
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    public static HeldItem of(TbId item) {
        return new HeldItem(item, Set.of());
    }
}
