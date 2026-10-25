package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.Set;

public record ItemUse(TbId item, Set<TbId> tags, ItemRef ref, boolean sneaking) {
    public ItemUse {
        Objects.requireNonNull(item, "item");
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }
}
