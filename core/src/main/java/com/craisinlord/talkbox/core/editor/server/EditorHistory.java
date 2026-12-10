package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class EditorHistory {
    public static final String FOLDER = "history";
    public static final long DEFAULT_TOTAL_BYTES = 64L * 1024 * 1024;
    private static final int MAX_NAME = 32;
    private static final long UNKNOWN = -1;

    @FunctionalInterface
    interface Remover {
        void remove(Path file) throws IOException;
    }

    private final Path root;
    private final int perFile;
    private final long totalBytes;
    private final Remover remover;
    private long total = UNKNOWN;

    public EditorHistory(Path editorFolder, int perFile) {
        this(editorFolder, perFile, DEFAULT_TOTAL_BYTES);
    }

    EditorHistory(Path editorFolder, int perFile, long totalBytes) {
        this(editorFolder, perFile, totalBytes, Files::deleteIfExists);
    }

    EditorHistory(Path editorFolder, int perFile, long totalBytes, Remover remover) {
        this.root = Objects.requireNonNull(editorFolder, "editorFolder").toAbsolutePath().normalize().resolve(FOLDER);
        this.perFile = Math.max(1, perFile);
        this.totalBytes = totalBytes;
        this.remover = Objects.requireNonNull(remover, "remover");
    }

    private EditorHistory() {
        this.root = null;
        this.perFile = 0;
        this.totalBytes = 0;
        this.remover = file -> {};
    }

    public static EditorHistory none() {
        return new EditorHistory();
    }

    public Path folder(ContentKey key) throws IOException {
        try {
            Path folder = root;
            List<String> segments = EditorPaths.segments(key);
            for (int i = 1; i < segments.size(); i++) {
                folder = folder.resolve(segments.get(i));
            }
            return folder;
        } catch (EditorFileException e) {
            throw new IOException(e.getMessage());
        }
    }

    synchronized void keep(ContentKey key, byte[] before, String player, long now) throws IOException {
        if (root == null) {
            return;
        }
        Path folder = folder(key);
        Files.createDirectories(folder);
        if (!folder.toRealPath().equals(root.toRealPath().resolve(root.relativize(folder).toString()))) {
            throw new IOException("the history folder is behind a link");
        }
        String name = safe(player);
        String extension = EditorPaths.extension(key);
        Path file = folder.resolve(now + "-" + name + extension);
        for (int copy = 2; Files.exists(file, LinkOption.NOFOLLOW_LINKS); copy++) {
            file = folder.resolve(now + "-" + copy + "-" + name + extension);
        }
        Files.write(file, before);
        try {
            trim(folder, before.length);
        } catch (IOException | UncheckedIOException e) {
            total = UNKNOWN;
        }
    }

    private void trim(Path folder, long added) throws IOException {
        List<Path> kept = files(folder, 1);
        while (kept.size() > perFile) {
            added -= removed(kept.remove(0));
        }
        total = total == UNKNOWN ? size(files(root, Integer.MAX_VALUE)) : total + added;
        if (total <= totalBytes) {
            return;
        }
        List<Path> all = files(root, Integer.MAX_VALUE);
        total = size(all);
        Map<Path, Path> newest = new HashMap<>();
        all.forEach(file -> newest.put(file.getParent(), file));
        for (Path file : all) {
            if (total <= totalBytes) {
                return;
            }
            if (!file.equals(newest.get(file.getParent()))) {
                total -= removed(file);
            }
        }
    }

    private long removed(Path file) {
        try {
            long size = Files.size(file);
            remover.remove(file);
            return size;
        } catch (IOException | UncheckedIOException e) {
            return 0;
        }
    }

    private static long size(List<Path> files) throws IOException {
        long size = 0;
        for (Path file : files) {
            size += Files.size(file);
        }
        return size;
    }

    private static List<Path> files(Path folder, int depth) throws IOException {
        try (Stream<Path> files = Files.walk(folder, depth)) {
            return files.filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS))
                    .sorted(Comparator.comparingLong(EditorHistory::time).thenComparing(file -> file.getFileName().toString()))
                    .collect(Collectors.toCollection(ArrayList::new));
        }
    }

    private static long time(Path file) {
        String name = file.getFileName().toString();
        int dash = name.indexOf('-');
        try {
            return dash <= 0 ? 0 : Long.parseLong(name.substring(0, dash));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    static String safe(String player) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < player.length() && out.length() < MAX_NAME; i++) {
            char c = player.charAt(i);
            out.append(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' ? c : '_');
        }
        return out.length() == 0 ? "unknown" : out.toString();
    }
}
