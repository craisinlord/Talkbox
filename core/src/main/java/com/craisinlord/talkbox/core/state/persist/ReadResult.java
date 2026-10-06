package com.craisinlord.talkbox.core.state.persist;

import com.google.gson.JsonObject;

public sealed interface ReadResult {
    record Missing() implements ReadResult {
    }

    record Loaded(JsonObject document, int originalSchema, int currentSchema) implements ReadResult {
        public boolean migrated() {
            return originalSchema != currentSchema;
        }
    }

    record Rejected(StorageEvent event) implements ReadResult {
    }
}
