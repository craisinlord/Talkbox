package com.craisinlord.talkbox.core.quest.objective;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import java.util.Objects;
import java.util.Set;

public record IdMatcher(TbId id, boolean tag) {
    public IdMatcher {
        Objects.requireNonNull(id, "id");
    }

    public static IdMatcher parse(String text, String defaultNamespace) {
        String trimmed = text.trim();
        if (trimmed.startsWith("#")) {
            return new IdMatcher(TbId.parse(trimmed.substring(1), defaultNamespace), true);
        }
        return new IdMatcher(TbId.parse(trimmed, defaultNamespace), false);
    }

    public boolean matches(TbId candidate, Set<TbId> tags) {
        return tag ? tags.contains(id) : id.equals(candidate);
    }

    public ItemMatcher toItemMatcher() {
        return tag ? ItemMatcher.tag(id) : ItemMatcher.item(id);
    }

    @Override
    public String toString() {
        return (tag ? "#" : "") + id;
    }
}
