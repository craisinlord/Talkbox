package com.craisinlord.talkbox.core.state.persist;

import java.util.Objects;

public record DocumentKind(String name, MigrationChain migrations) {
    public DocumentKind {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(migrations, "migrations");
    }

    public int currentSchema() {
        return migrations.currentVersion();
    }
}
