package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record ItemMatcher(TbId id, boolean tag, String components) {
    public ItemMatcher {
        Objects.requireNonNull(id, "id");
    }

    public static ItemMatcher item(TbId id) {
        return new ItemMatcher(id, false, null);
    }

    public static ItemMatcher tag(TbId id) {
        return new ItemMatcher(id, true, null);
    }

    public static ItemMatcher parse(String text, String defaultNamespace) {
        String trimmed = text.trim();
        if (trimmed.startsWith("#")) {
            return tag(TbId.parse(trimmed.substring(1), defaultNamespace));
        }
        return item(TbId.parse(trimmed, defaultNamespace));
    }

    @Override
    public String toString() {
        return (tag ? "#" : "") + id + (components == null ? "" : components);
    }
}
