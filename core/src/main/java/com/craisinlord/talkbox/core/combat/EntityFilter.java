package com.craisinlord.talkbox.core.combat;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public record EntityFilter(Set<TbId> ids, Set<TbId> tags) {
    public static final EntityFilter NONE = new EntityFilter(Set.of(), Set.of());
    public static final String TAG_PREFIX = "#";
    public static final String DEFAULT_NAMESPACE = "minecraft";

    public EntityFilter {
        ids = ids == null ? Set.of() : Set.copyOf(ids);
        tags = tags == null ? Set.of() : Set.copyOf(tags);
    }

    public static EntityFilter of(List<String> entries) {
        Set<TbId> ids = new LinkedHashSet<>();
        Set<TbId> tags = new LinkedHashSet<>();
        for (String entry : entries) {
            if (entry.startsWith(TAG_PREFIX)) {
                TbId tag = TbId.tryParse(entry.substring(TAG_PREFIX.length()), DEFAULT_NAMESPACE);
                if (tag != null) {
                    tags.add(tag);
                }
            } else {
                TbId id = TbId.tryParse(entry, DEFAULT_NAMESPACE);
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return new EntityFilter(ids, tags);
    }

    public boolean isEmpty() {
        return ids.isEmpty() && tags.isEmpty();
    }

    public boolean matches(TbId type, Predicate<TbId> hasTag) {
        if (type != null && ids.contains(type)) {
            return true;
        }
        if (hasTag == null) {
            return false;
        }
        for (TbId tag : tags) {
            if (hasTag.test(tag)) {
                return true;
            }
        }
        return false;
    }

    public EntityFilter plus(EntityFilter other) {
        if (other == null || other.isEmpty()) {
            return this;
        }
        if (isEmpty()) {
            return other;
        }
        Set<TbId> mergedIds = new LinkedHashSet<>(ids);
        mergedIds.addAll(other.ids);
        Set<TbId> mergedTags = new LinkedHashSet<>(tags);
        mergedTags.addAll(other.tags);
        return new EntityFilter(mergedIds, mergedTags);
    }

    public List<String> entries() {
        List<String> entries = new ArrayList<>();
        ids.forEach(id -> entries.add(id.toString()));
        tags.forEach(tag -> entries.add(TAG_PREFIX + tag));
        return entries;
    }
}
