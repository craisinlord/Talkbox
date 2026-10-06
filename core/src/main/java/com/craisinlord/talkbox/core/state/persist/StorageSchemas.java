package com.craisinlord.talkbox.core.state.persist;

import java.util.Objects;

public record StorageSchemas(DocumentKind player, DocumentKind global, DocumentKind world) {
    public static final StorageSchemas CURRENT = new StorageSchemas(
            new DocumentKind("player", MigrationChain.initial()),
            new DocumentKind("global", MigrationChain.initial()),
            new DocumentKind("world", MigrationChain.initial()));

    public StorageSchemas {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(global, "global");
        Objects.requireNonNull(world, "world");
    }

    public StorageSchemas withPlayer(DocumentKind kind) {
        return new StorageSchemas(kind, global, world);
    }
}
