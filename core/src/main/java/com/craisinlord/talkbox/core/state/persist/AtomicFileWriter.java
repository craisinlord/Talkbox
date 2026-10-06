package com.craisinlord.talkbox.core.state.persist;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

public final class AtomicFileWriter {
    public static final String TEMP_SUFFIX = ".tmp";
    public static final String BACKUP_SUFFIX = ".bak";

    private AtomicFileWriter() {
    }

    public static Path tempFile(Path target) {
        return target.resolveSibling(target.getFileName() + TEMP_SUFFIX);
    }

    public static Path backupFile(Path target) {
        return target.resolveSibling(target.getFileName() + BACKUP_SUFFIX);
    }

    public static void write(Path target, String content) throws IOException {
        Path parent = target.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = tempFile(target);
        writeSynced(temp, content.getBytes(StandardCharsets.UTF_8));
        if (Files.isRegularFile(target)) {
            Files.copy(target, backupFile(target), StandardCopyOption.REPLACE_EXISTING);
        }
        move(temp, target);
    }

    private static void writeSynced(Path file, byte[] bytes) throws IOException {
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            while (buffer.hasRemaining()) {
                channel.write(buffer);
            }
            channel.force(true);
        }
    }

    private static void move(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
