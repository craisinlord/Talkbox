package com.craisinlord.talkbox.core.authoring.watch;

import java.nio.file.Path;
import java.util.Objects;

public record WatchedRoot(Kind kind, Path folder) {
    public enum Kind {
        GLOBAL_PACKS("global packs"), DEV_PACKS("dev packs"), WORLD_DATAPACKS("world datapacks");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public WatchedRoot {
        Objects.requireNonNull(kind, "kind");
        folder = Objects.requireNonNull(folder, "folder").toAbsolutePath().normalize();
    }

    public boolean isDatapacks() {
        return kind == Kind.WORLD_DATAPACKS;
    }
}
