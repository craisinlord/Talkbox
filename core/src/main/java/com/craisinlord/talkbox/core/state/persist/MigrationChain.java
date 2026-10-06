package com.craisinlord.talkbox.core.state.persist;

import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class MigrationChain {
    private final int currentVersion;
    private final Map<Integer, SchemaMigration> migrations;

    private MigrationChain(int currentVersion, Map<Integer, SchemaMigration> migrations) {
        this.currentVersion = currentVersion;
        this.migrations = migrations;
    }

    public static MigrationChain initial() {
        return of(1, List.of());
    }

    public static MigrationChain of(int currentVersion, List<SchemaMigration> steps) {
        if (currentVersion < 1) {
            throw new IllegalArgumentException("currentVersion must be at least 1 but was " + currentVersion);
        }
        Map<Integer, SchemaMigration> byVersion = new TreeMap<>();
        for (SchemaMigration step : steps) {
            int from = step.fromVersion();
            if (from < 1 || from >= currentVersion) {
                throw new IllegalArgumentException("Migration from " + from + " is outside 1.." + (currentVersion - 1));
            }
            if (byVersion.put(from, step) != null) {
                throw new IllegalArgumentException("Duplicate migration from version " + from);
            }
        }
        for (int version = 1; version < currentVersion; version++) {
            if (!byVersion.containsKey(version)) {
                throw new IllegalArgumentException("Missing migration from version " + version + " to " + (version + 1));
            }
        }
        return new MigrationChain(currentVersion, Map.copyOf(byVersion));
    }

    public int currentVersion() {
        return currentVersion;
    }

    public boolean needsUpgrade(int version) {
        return version < currentVersion;
    }

    public JsonObject upgrade(JsonObject document, int fromVersion) {
        if (fromVersion < 1) {
            throw new UnsupportedSchemaException("Schema " + fromVersion + " is not a valid version");
        }
        if (fromVersion > currentVersion) {
            throw new UnsupportedSchemaException("Schema " + fromVersion + " is newer than supported schema " + currentVersion);
        }
        JsonObject result = document.deepCopy();
        for (int version = fromVersion; version < currentVersion; version++) {
            JsonObject migrated = migrations.get(version).migrate(result);
            if (migrated == null) {
                throw new IllegalStateException("Migration from version " + version + " returned null");
            }
            result = migrated;
            result.addProperty(DocumentFiles.SCHEMA_KEY, version + 1);
        }
        return result;
    }
}
