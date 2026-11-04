package com.craisinlord.talkbox.core.authoring;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.Supplier;

public final class AuthoringExports {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    public record Written(Path file, int bytes) {}

    private final Path folder;
    private final Supplier<LocalDateTime> clock;

    public AuthoringExports(Path folder, Supplier<LocalDateTime> clock) {
        this.folder = Objects.requireNonNull(folder, "folder");
        this.clock = clock;
    }

    public static AuthoringExports unstamped(Path folder) {
        return new AuthoringExports(folder, null);
    }

    public static Path folder(Path gameDirectory) {
        return gameDirectory.resolve("talkbox").resolve("exports");
    }

    public Path folder() {
        return folder;
    }

    public String fileName(String kind, ExportScope scope, String extension) {
        return kind + "-" + scope.fileTag() + (clock == null ? "" : "-" + STAMP.format(clock.get())) + "." + extension;
    }

    public Written write(String kind, ExportScope scope, String extension, String text) throws IOException {
        Files.createDirectories(folder);
        Path target = folder.resolve(fileName(kind, scope, extension));
        Path temp = folder.resolve(target.getFileName() + ".tmp");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Files.write(temp, bytes);
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        return new Written(target.toAbsolutePath(), bytes.length);
    }
}
