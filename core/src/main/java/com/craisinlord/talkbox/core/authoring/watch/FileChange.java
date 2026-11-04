package com.craisinlord.talkbox.core.authoring.watch;

import java.nio.file.Path;
import java.util.Objects;

public record FileChange(Path path, Type type) {
    public enum Type { CREATED, MODIFIED, DELETED, OVERFLOW }

    public FileChange {
        Objects.requireNonNull(type, "type");
        path = path == null ? null : path.toAbsolutePath().normalize();
    }

    public static FileChange overflow(WatchedRoot root) {
        return new FileChange(root.folder(), Type.OVERFLOW);
    }
}
