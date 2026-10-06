package com.craisinlord.talkbox.core.state.persist;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

public record StorageEvent(Type type, Path file, Optional<Path> backup, String message, Optional<Throwable> cause) {
    public enum Type {
        MIGRATED(false),
        CORRUPT_BACKED_UP(true),
        UNSUPPORTED_SCHEMA(true),
        INVALID_DATA(true),
        RESTORED_FROM_BACKUP(true),
        SECTION_SET_ASIDE(true),
        SECTION_RESTORED(true),
        ENCODE_FAILED(true),
        READ_FAILED(true),
        WRITE_FAILED(true);

        private final boolean problem;

        Type(boolean problem) {
            this.problem = problem;
        }

        public boolean isProblem() {
            return problem;
        }
    }

    public StorageEvent {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(backup, "backup");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(cause, "cause");
    }

    public static StorageEvent of(Type type, Path file, String message) {
        return new StorageEvent(type, file, Optional.empty(), message, Optional.empty());
    }

    public static StorageEvent backedUp(Type type, Path file, Path backup, String message) {
        return new StorageEvent(type, file, Optional.of(backup), message, Optional.empty());
    }

    public static StorageEvent encodeFailed(Path file, RuntimeException error) {
        return failure(Type.ENCODE_FAILED, file, "Could not encode state; kept in memory: " + error, error);
    }

    public static StorageEvent failure(Type type, Path file, String message, Throwable cause) {
        return new StorageEvent(type, file, Optional.empty(), message, Optional.of(cause));
    }

    public String describe() {
        return type + " " + file + ": " + message + backup.map(path -> " (backup: " + path + ")").orElse("");
    }
}
