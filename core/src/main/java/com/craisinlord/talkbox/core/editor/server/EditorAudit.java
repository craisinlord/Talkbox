package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.load.ContentKey;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class EditorAudit {
    public static final String FILE = "audit.log";
    public static final String OLD_FILE = "audit.1.log";
    public static final long DEFAULT_MAX_BYTES = 4L * 1024 * 1024;
    private static final int SHORT_REVISION = 12;
    private static final int MAX_DETAIL = 200;

    private final Path folder;
    private final long maxBytes;

    public EditorAudit(Path editorFolder) {
        this(editorFolder, DEFAULT_MAX_BYTES);
    }

    EditorAudit(Path editorFolder, long maxBytes) {
        this.folder = Objects.requireNonNull(editorFolder, "editorFolder");
        this.maxBytes = maxBytes;
    }

    public static String line(long now, UUID player, String name, String action, ContentKey file, String source, String before, String after,
            String detail) {
        return Instant.ofEpochMilli(now) + " " + EditorHistory.safe(name) + " " + player + " " + action + " " + file + " in " + clean(source) + " "
                + shorten(before) + " -> " + shorten(after) + (detail.isEmpty() ? "" : " " + clean(detail));
    }

    public void append(String line) throws IOException {
        Files.createDirectories(folder);
        Path file = folder.resolve(FILE);
        if (Files.exists(file) && Files.size(file) >= maxBytes) {
            Files.move(file, folder.resolve(OLD_FILE), StandardCopyOption.REPLACE_EXISTING);
        }
        Files.writeString(file, line + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private static String shorten(String revision) {
        return revision.length() <= SHORT_REVISION ? revision : revision.substring(0, SHORT_REVISION);
    }

    private static String clean(String text) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length() && out.length() < MAX_DETAIL; i++) {
            char c = text.charAt(i);
            out.append(Character.isISOControl(c) || c == ' ' || c == ' ' ? ' ' : c);
        }
        return out.toString();
    }
}
