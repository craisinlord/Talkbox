package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Predicate;

public final class ContentDiff {
    private final Set<ContentKey> changed;

    private ContentDiff(Set<ContentKey> changed) {
        this.changed = Collections.unmodifiableSet(changed);
    }

    public static ContentDiff between(ContentSet before, ContentSet after) {
        Set<ContentKey> keys = new TreeSet<>(before.keys());
        keys.addAll(after.keys());
        keys.removeIf(key -> before.contains(key) && after.contains(key) && before.fingerprint(key).isPresent()
                && before.fingerprint(key).equals(after.fingerprint(key)));
        return new ContentDiff(keys);
    }

    public Set<ContentKey> changed() {
        return changed;
    }

    public boolean isEmpty() {
        return changed.isEmpty();
    }

    public boolean touches(String category, TbId id) {
        return id != null && changed.contains(new ContentKey(category, id));
    }

    public Predicate<TbId> in(String category) {
        return id -> touches(category, id);
    }
}
