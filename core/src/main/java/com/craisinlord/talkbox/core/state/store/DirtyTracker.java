package com.craisinlord.talkbox.core.state.store;

import java.util.concurrent.atomic.AtomicLong;

public final class DirtyTracker {
    private final AtomicLong revision = new AtomicLong();
    private final AtomicLong savedRevision = new AtomicLong();

    public void markDirty() {
        revision.incrementAndGet();
    }

    public long revision() {
        return revision.get();
    }

    public long savedRevision() {
        return savedRevision.get();
    }

    public boolean isDirty() {
        return revision.get() != savedRevision.get();
    }

    public void markSaved(long savedAt) {
        savedRevision.accumulateAndGet(Math.min(savedAt, revision.get()), Math::max);
    }

    public void markClean() {
        savedRevision.set(revision.get());
    }
}
