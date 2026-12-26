package com.craisinlord.talkbox.core.state.persist;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

final class WriteQueue {
    private record PendingWrite(Path file, Supplier<String> content, Runnable onWritten) {
    }

    private final Object pendingLock = new Object();
    private final Object diskLock = new Object();
    private final Map<Path, PendingWrite> pending = new LinkedHashMap<>();
    private final AtomicBoolean scheduled = new AtomicBoolean();
    private final AtomicLong batches = new AtomicLong();
    private final Executor executor;
    private final StorageListener listener;

    WriteQueue(Executor executor, StorageListener listener) {
        this.executor = executor;
        this.listener = listener;
    }

    void enqueue(Path file, Supplier<String> content, Runnable onWritten) {
        synchronized (pendingLock) {
            pending.put(file, new PendingWrite(file, content, onWritten));
        }
    }

    void schedule() {
        if (!hasPending() || !scheduled.compareAndSet(false, true)) {
            return;
        }
        try {
            executor.execute(() -> {
                scheduled.set(false);
                drain();
            });
        } catch (RejectedExecutionException e) {
            scheduled.set(false);
        }
    }

    void drain() {
        synchronized (diskLock) {
            List<PendingWrite> batch;
            synchronized (pendingLock) {
                if (pending.isEmpty()) {
                    return;
                }
                batch = new ArrayList<>(pending.values());
                pending.clear();
            }
            batches.incrementAndGet();
            for (PendingWrite write : batch) {
                writeOne(write);
            }
        }
    }

    <T> T exclusive(Supplier<T> action) {
        synchronized (diskLock) {
            drain();
            return action.get();
        }
    }

    Optional<String> unwritten(Path file) {
        PendingWrite write;
        synchronized (pendingLock) {
            write = pending.get(file);
        }
        return write == null ? Optional.empty() : Optional.of(write.content().get());
    }

    boolean hasPending() {
        synchronized (pendingLock) {
            return !pending.isEmpty();
        }
    }

    int pendingCount() {
        synchronized (pendingLock) {
            return pending.size();
        }
    }

    long batchCount() {
        return batches.get();
    }

    private void writeOne(PendingWrite write) {
        String content;
        try {
            content = write.content().get();
        } catch (RuntimeException e) {
            listener.onEvent(StorageEvent.encodeFailed(write.file(), e));
            return;
        }
        try {
            AtomicFileWriter.write(write.file(), content);
        } catch (IOException | RuntimeException e) {
            listener.onEvent(StorageEvent.failure(StorageEvent.Type.WRITE_FAILED, write.file(), "Could not write file; will retry", e));
            synchronized (pendingLock) {
                pending.putIfAbsent(write.file(), new PendingWrite(write.file(), () -> content, write.onWritten()));
            }
            return;
        }
        write.onWritten().run();
    }
}
