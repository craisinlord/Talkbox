package com.craisinlord.talkbox.core.state.persist;

import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.function.UnaryOperator;

public interface SchemaMigration {
    int fromVersion();

    JsonObject migrate(JsonObject document);

    default int toVersion() {
        return fromVersion() + 1;
    }

    static SchemaMigration of(int fromVersion, UnaryOperator<JsonObject> migration) {
        Objects.requireNonNull(migration, "migration");
        if (fromVersion < 1) {
            throw new IllegalArgumentException("fromVersion must be at least 1 but was " + fromVersion);
        }
        return new SchemaMigration() {
            @Override
            public int fromVersion() {
                return fromVersion;
            }

            @Override
            public JsonObject migrate(JsonObject document) {
                return migration.apply(document);
            }

            @Override
            public String toString() {
                return "SchemaMigration[" + fromVersion + " -> " + (fromVersion + 1) + "]";
            }
        };
    }
}
