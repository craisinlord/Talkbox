package com.craisinlord.talkbox.core.load.source;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class FileTexts {
    public static final FileTexts NONE = new FileTexts(false);
    private static final long SETTLED_MILLIS = 3_000;

    private record Kept(long size, long modified, String text) {}

    private final boolean keeps;
    private final Map<Path, Kept> kept = new ConcurrentHashMap<>();

    public FileTexts() {
        this(true);
    }

    private FileTexts(boolean keeps) {
        this.keeps = keeps;
    }

    String read(Path file, BasicFileAttributes listed) {
        if (!keeps || !listed.isRegularFile()) {
            return read(file);
        }
        long modified = listed.lastModifiedTime().toMillis();
        Kept known = kept.get(file);
        if (known != null && known.size() == listed.size() && known.modified() == modified) {
            return known.text();
        }
        String text = read(file);
        if (Math.abs(System.currentTimeMillis() - modified) > SETTLED_MILLIS) {
            kept.put(file, new Kept(listed.size(), modified, text));
        } else {
            kept.remove(file);
        }
        return text;
    }

    void keepOnly(Path folder, Collection<Path> files) {
        if (keeps) {
            HashSet<Path> current = new HashSet<>(files);
            kept.keySet().removeIf(file -> file.startsWith(folder) && !current.contains(file));
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
