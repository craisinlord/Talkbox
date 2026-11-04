package com.craisinlord.talkbox.core.authoring.watch;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class ProblemLocator {
    public record Located(Path file, int line, String display) {
        public String clipboard() {
            return file + ":" + line;
        }
    }

    record Entry(String category, Path file, WatchedRoot root) {}

    private final Map<TbId, List<Entry>> files;
    private final Function<Path, Optional<String>> reader;
    private final Map<Path, Optional<String>> cache = new HashMap<>();

    ProblemLocator(Map<TbId, List<Entry>> files, Function<Path, Optional<String>> reader) {
        this.files = files;
        this.reader = reader;
    }

    public static ProblemLocator scan(List<WatchedRoot> roots, Function<Path, Optional<String>> reader) {
        Map<TbId, List<Entry>> files = new LinkedHashMap<>();
        for (WatchedRoot root : order(roots)) {
            walk(root, root.folder(), files);
        }
        return new ProblemLocator(files, reader);
    }

    public static ProblemLocator scanPack(Path pack, Function<Path, Optional<String>> reader) {
        Path normalized = pack.toAbsolutePath().normalize();
        Path parent = normalized.getParent() == null ? normalized : normalized.getParent();
        Map<TbId, List<Entry>> files = new LinkedHashMap<>();
        walk(new WatchedRoot(WatchedRoot.Kind.GLOBAL_PACKS, parent), normalized, files);
        return new ProblemLocator(files, reader);
    }

    private static void walk(WatchedRoot root, Path start, Map<TbId, List<Entry>> files) {
        if (!Files.isDirectory(start)) {
            return;
        }
        try {
            Files.walkFileTree(start, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return ChangeClassifier.shouldWatchDirectory(root, dir) ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    ChangeClassifier.classify(new FileChange(file, FileChange.Type.MODIFIED), List.of(root))
                            .filter(change -> !change.structural())
                            .ifPresent(change -> files.computeIfAbsent(change.id(), key -> new ArrayList<>())
                                    .add(new Entry(change.category(), change.file(), root)));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException failure) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            return;
        }
    }

    public static Optional<String> readFile(Path file) {
        try {
            return Optional.of(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    public Optional<Located> locate(ContentProblems.Problem problem) {
        if (problem.file() == null) {
            return Optional.empty();
        }
        List<Entry> candidates = files.get(problem.file());
        if (candidates == null || candidates.isEmpty()) {
            return Optional.empty();
        }
        Entry chosen = null;
        for (Entry entry : candidates) {
            if (problem.category() == null || entry.category().equals(problem.category())) {
                chosen = entry;
            }
        }
        if (chosen == null) {
            chosen = candidates.get(candidates.size() - 1);
        }
        Optional<String> text = cache.computeIfAbsent(chosen.file(), reader);
        int line = text.map(json -> JsonLocator.line(json, problem.location())).orElse(1);
        Path display = chosen.root().folder().relativize(chosen.file());
        return Optional.of(new Located(chosen.file(), line, display.toString().replace('\\', '/') + ":" + line));
    }

    private static List<WatchedRoot> order(List<WatchedRoot> roots) {
        List<WatchedRoot> ordered = new ArrayList<>();
        for (WatchedRoot.Kind kind : List.of(WatchedRoot.Kind.WORLD_DATAPACKS, WatchedRoot.Kind.GLOBAL_PACKS, WatchedRoot.Kind.DEV_PACKS)) {
            for (WatchedRoot root : roots) {
                if (root.kind() == kind) {
                    ordered.add(root);
                }
            }
        }
        return ordered;
    }
}
