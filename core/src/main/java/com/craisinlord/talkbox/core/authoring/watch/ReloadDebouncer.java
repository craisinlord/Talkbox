package com.craisinlord.talkbox.core.authoring.watch;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class ReloadDebouncer {
    // editors save in bursts (tmp file, rename, etc), 400ms quiet catches most. 3s cap so a constant writer still reloads
    public static final long DEFAULT_QUIET_MILLIS = 400;
    public static final long DEFAULT_MAX_DELAY_MILLIS = 3_000;

    private final long quietMillis;
    private final long maxDelayMillis;
    private final Map<Path, ContentChange> files = new LinkedHashMap<>();
    private final Map<WatchedRoot, ContentChange> structural = new LinkedHashMap<>();
    private long firstAt;
    private long lastAt;

    public ReloadDebouncer(long quietMillis, long maxDelayMillis) {
        if (quietMillis < 0 || maxDelayMillis < quietMillis) {
            throw new IllegalArgumentException("need 0 <= quiet <= max delay");
        }
        this.quietMillis = quietMillis;
        this.maxDelayMillis = maxDelayMillis;
    }

    public static ReloadDebouncer standard() {
        return new ReloadDebouncer(DEFAULT_QUIET_MILLIS, DEFAULT_MAX_DELAY_MILLIS);
    }

    public void offer(ContentChange change, long now) {
        if (!pending()) {
            firstAt = now;
        }
        lastAt = now;
        if (change.structural()) {
            structural.putIfAbsent(change.root(), change);
            return;
        }
        files.remove(change.file());
        files.put(change.file(), change);
    }

    public boolean pending() {
        return !files.isEmpty() || !structural.isEmpty();
    }

    public Optional<ChangeBatch> poll(long now) {
        if (!pending()) {
            return Optional.empty();
        }
        if (now - lastAt < quietMillis && now - firstAt < maxDelayMillis) {
            return Optional.empty();
        }
        List<ContentChange> changes = new ArrayList<>(files.values());
        changes.addAll(structural.values());
        clear();
        return Optional.of(new ChangeBatch(changes));
    }

    public void clear() {
        files.clear();
        structural.clear();
    }
}
