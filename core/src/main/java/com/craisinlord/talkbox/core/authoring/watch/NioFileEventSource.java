package com.craisinlord.talkbox.core.authoring.watch;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.ClosedWatchServiceException;
import java.nio.file.FileSystems;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.LongSupplier;
import java.util.stream.Stream;

public final class NioFileEventSource implements FileEventSource {
    public static final String THREAD_NAME = "Talkbox dev file watcher";
    private static final long POLL_MILLIS = 250;
    private static final long ROOT_RECHECK_MILLIS = 2_000;
    private static final long RESCAN_MILLIS = 1_000;
    private static final long JOIN_MILLIS = 2_000;
    private static final int MAX_QUEUED = 10_000;

    private final WatchService service;
    private final List<WatchedRoot> roots;
    private final Map<WatchKey, Path> keys = new ConcurrentHashMap<>();
    private final Set<WatchedRoot> missing = ConcurrentHashMap.newKeySet();
    private final Queue<FileChange> queue = new ConcurrentLinkedQueue<>();
    private final LongSupplier clock;
    private final Consumer<String> log;
    private final int maxQueued;
    private final Thread thread;
    private volatile boolean open = true;
    private long lastRootCheck;
    private long lastRescan = Long.MIN_VALUE / 2;
    private boolean lost;
    private boolean rescanning;

    private NioFileEventSource(WatchService service, List<WatchedRoot> roots, LongSupplier clock, Consumer<String> log, int maxQueued) {
        this.service = service;
        this.roots = List.copyOf(roots);
        this.clock = clock;
        this.log = log;
        this.maxQueued = maxQueued;
        this.thread = new Thread(this::run, THREAD_NAME);
        this.thread.setDaemon(true);
    }

    public static NioFileEventSource open(List<WatchedRoot> roots, LongSupplier clock, Consumer<String> log) throws IOException {
        return open(roots, clock, log, MAX_QUEUED);
    }

    static NioFileEventSource open(List<WatchedRoot> roots, LongSupplier clock, Consumer<String> log, int maxQueued) throws IOException {
        WatchService service = FileSystems.getDefault().newWatchService();
        NioFileEventSource source = new NioFileEventSource(service, roots, clock, log, maxQueued);
        try {
            for (WatchedRoot root : roots) {
                if (Files.isDirectory(root.folder())) {
                    source.registerTree(root, root.folder(), false);
                } else {
                    source.missing.add(root);
                }
            }
        } catch (IOException e) {
            source.close();
            throw e;
        } catch (RuntimeException e) {
            source.close();
            throw new IOException(e.getMessage(), e);
        }
        source.lastRootCheck = clock.getAsLong();
        source.thread.start();
        return source;
    }

    public int watchedDirectories() {
        return keys.size();
    }

    public Set<WatchedRoot> missingRoots() {
        return Set.copyOf(missing);
    }

    public boolean threadAlive() {
        return thread.isAlive();
    }

    @Override
    public List<FileChange> drain() {
        List<FileChange> drained = new ArrayList<>();
        FileChange change;
        while ((change = queue.poll()) != null) {
            drained.add(change);
        }
        return drained;
    }

    @Override
    public boolean isOpen() {
        return open;
    }

    @Override
    public void close() {
        open = false;
        try {
            service.close();
        } catch (IOException e) {
            log.accept("Talkbox dev watcher close failed: " + e.getMessage());
        }
        if (thread.isAlive() && Thread.currentThread() != thread) {
            thread.interrupt();
            try {
                thread.join(JOIN_MILLIS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        keys.clear();
        queue.clear();
    }

    private void run() {
        while (open) {
            WatchKey key;
            try {
                key = service.poll(POLL_MILLIS, TimeUnit.MILLISECONDS);
            } catch (InterruptedException | ClosedWatchServiceException e) {
                break;
            }
            try {
                if (key != null) {
                    take(key);
                }
                rescanAfterLoss();
                recheckMissingRoots();
            } catch (ClosedWatchServiceException e) {
                break;
            }
        }
    }

    private void take(WatchKey key) {
        Path directory = keys.get(key);
        for (WatchEvent<?> event : key.pollEvents()) {
            handle(directory, event);
        }
        if (!key.reset()) {
            keys.remove(key);
        }
    }

    private void rescanAfterLoss() {
        long now = clock.getAsLong();
        if (!lost || now - lastRescan < RESCAN_MILLIS) {
            return;
        }
        lost = false;
        lastRescan = now;
        rescanning = true;
        try {
            queue.removeIf(change -> change.type() != FileChange.Type.DELETED);
            roots.forEach(root -> push(FileChange.overflow(root)));
            for (WatchedRoot root : roots) {
                if (Files.isDirectory(root.folder())) {
                    missing.remove(root);
                    watch(root, root.folder());
                } else {
                    missing.add(root);
                }
            }
        } finally {
            rescanning = false;
        }
    }

    private void recheckMissingRoots() {
        long now = clock.getAsLong();
        if (missing.isEmpty() || now - lastRootCheck < ROOT_RECHECK_MILLIS) {
            return;
        }
        lastRootCheck = now;
        for (WatchedRoot root : List.copyOf(missing)) {
            if (Files.isDirectory(root.folder())) {
                missing.remove(root);
                watch(root, root.folder());
            }
        }
    }

    private void watch(WatchedRoot root, Path start) {
        try {
            registerTree(root, start, true);
        } catch (IOException | UncheckedIOException e) {
            log.accept("Talkbox dev watcher could not watch " + start + ": " + e.getMessage());
        }
    }

    private void handle(Path directory, WatchEvent<?> event) {
        if (event.kind() == StandardWatchEventKinds.OVERFLOW || directory == null) {
            lost = true;
            return;
        }
        Path path = directory.resolve((Path) event.context());
        FileChange.Type type = event.kind() == StandardWatchEventKinds.ENTRY_CREATE ? FileChange.Type.CREATED
                : event.kind() == StandardWatchEventKinds.ENTRY_DELETE ? FileChange.Type.DELETED : FileChange.Type.MODIFIED;
        push(new FileChange(path, type));
        if (type == FileChange.Type.CREATED && Files.isDirectory(path)) {
            WatchedRoot root = rootOf(path);
            if (root != null && ChangeClassifier.shouldWatchDirectory(root, path)) {
                watch(root, path);
            }
        }
    }

    private void registerTree(WatchedRoot root, Path start, boolean announceFiles) throws IOException {
        if (!open) {
            return;
        }
        List<Path> directories = new ArrayList<>();
        Files.walkFileTree(start, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                if (!ChangeClassifier.shouldWatchDirectory(root, dir)) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                directories.add(dir);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException failure) {
                return FileVisitResult.CONTINUE;
            }
        });
        for (Path directory : directories) {
            if (!open) {
                return;
            }
            try {
                register(directory, announceFiles);
            } catch (NoSuchFileException e) {
                continue;
            }
        }
    }

    private void register(Path directory, boolean announceFiles) throws IOException {
        WatchKey key = directory.register(service, StandardWatchEventKinds.ENTRY_CREATE, StandardWatchEventKinds.ENTRY_DELETE,
                StandardWatchEventKinds.ENTRY_MODIFY);
        keys.put(key, directory);
        if (announceFiles) {
            try (Stream<Path> files = Files.list(directory)) {
                files.filter(Files::isRegularFile).forEach(file -> push(new FileChange(file, FileChange.Type.CREATED)));
            }
        }
    }

    private WatchedRoot rootOf(Path path) {
        Path normalized = path.toAbsolutePath().normalize();
        for (WatchedRoot root : roots) {
            if (normalized.startsWith(root.folder())) {
                return root;
            }
        }
        return null;
    }

    private void push(FileChange change) {
        if (!rescanning && queue.size() >= maxQueued) {
            queue.clear();
            lost = true;
            return;
        }
        queue.add(change);
    }
}
