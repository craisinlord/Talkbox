package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Comparator;
import java.util.Objects;

public record ContentKey(String category, TbId id) implements Comparable<ContentKey> {
    private static final Comparator<ContentKey> ORDER = Comparator.comparing(ContentKey::category).thenComparing(ContentKey::id);

    public ContentKey {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(id, "id");
    }

    public static ContentKey npc(TbId id) {
        return new ContentKey(ContentCategories.NPC, id);
    }

    public static ContentKey dialogue(TbId id) {
        return new ContentKey(ContentCategories.DIALOGUE, id);
    }

    public static ContentKey template(TbId id) {
        return new ContentKey(ContentCategories.TEMPLATE, id);
    }

    @Override
    public int compareTo(ContentKey other) {
        return ORDER.compare(this, other);
    }

    @Override
    public String toString() {
        return category + " " + id;
    }
}
