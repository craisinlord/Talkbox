package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.api.TbId;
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

    public boolean matches(TbId value, Set<TbId> tags) {
        if (tag) {
            return tags != null && tags.contains(id);
        }
        return id.equals(value);
    }

    public int specificity() {
        return tag ? 1 : 2;
    }

    @Override
    public String toString() {
        return (tag ? "#" : "") + id;
    }
}
