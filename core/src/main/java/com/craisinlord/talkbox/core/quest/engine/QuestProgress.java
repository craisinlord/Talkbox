package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class QuestProgress {
    private final Map<TbId, QuestRecord> records = new LinkedHashMap<>();
    private final Set<TbId> tracked = new LinkedHashSet<>();
    private boolean dirty;
    private Runnable onChange = () -> {};

    public synchronized void onChange(Runnable listener) {
        onChange = Objects.requireNonNull(listener, "listener");
    }

    public synchronized Optional<QuestRecord> get(TbId quest) {
        return Optional.ofNullable(records.get(quest));
    }

    public synchronized void put(TbId quest, QuestRecord record) {
        Objects.requireNonNull(quest, "quest");
        Objects.requireNonNull(record, "record");
        changed(!record.equals(records.put(quest, record)));
    }

    public synchronized boolean remove(TbId quest) {
        boolean removed = records.remove(quest) != null;
        boolean untracked = tracked.remove(quest);
        changed(removed || untracked);
        return removed;
    }

    public synchronized List<TbId> questIds() {
        return new ArrayList<>(records.keySet());
    }

    public synchronized Map<TbId, QuestRecord> records() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(records));
    }

    public synchronized List<TbId> tracked() {
        return new ArrayList<>(tracked);
    }

    public synchronized boolean isTracked(TbId quest) {
        return tracked.contains(quest);
    }

    public synchronized boolean track(TbId quest) {
        boolean added = tracked.add(quest);
        changed(added);
        return added;
    }

    public synchronized boolean untrack(TbId quest) {
        boolean removed = tracked.remove(quest);
        changed(removed);
        return removed;
    }

    public synchronized boolean isEmpty() {
        return records.isEmpty() && tracked.isEmpty();
    }

    public synchronized void clear() {
        boolean any = !isEmpty();
        records.clear();
        tracked.clear();
        changed(any);
    }

    private void changed(boolean value) {
        if (value) {
            dirty = true;
            onChange.run();
        }
    }

    public synchronized boolean isDirty() {
        return dirty;
    }

    public synchronized void markClean() {
        dirty = false;
    }
}
