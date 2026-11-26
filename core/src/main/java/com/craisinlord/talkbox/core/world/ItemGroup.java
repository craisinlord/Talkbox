package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public record ItemGroup(TbId item, Set<TbId> tags, int count) {
    public ItemGroup {
        Objects.requireNonNull(item, "item");
        tags = tags == null ? Set.of() : Set.copyOf(tags);
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
    }

    public static List<ItemGroup> of(ItemMatcher matcher, int count) {
        return count < 1 ? List.of() : List.of(new ItemGroup(matcher.id(), matcher.tag() ? Set.of(matcher.id()) : Set.of(), count));
    }
}
