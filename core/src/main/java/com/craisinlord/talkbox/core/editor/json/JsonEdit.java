package com.craisinlord.talkbox.core.editor.json;

import com.google.gson.JsonElement;
import java.util.Objects;

public sealed interface JsonEdit {
    JsonPath path();

    record Set(JsonPath path, JsonElement value) implements JsonEdit {
        public Set {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(value, "value");
        }
    }

    record ReplaceString(JsonPath path, String text) implements JsonEdit {
        public ReplaceString {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(text, "text");
        }
    }

    record Insert(JsonPath path, int index, String key, JsonElement value) implements JsonEdit {
        public Insert {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(value, "value");
        }
    }

    record Remove(JsonPath path) implements JsonEdit {
        public Remove {
            Objects.requireNonNull(path, "path");
        }
    }

    record Move(JsonPath path, int from, int to) implements JsonEdit {
        public Move {
            Objects.requireNonNull(path, "path");
        }
    }

    record RenameKey(JsonPath path, String key) implements JsonEdit {
        public RenameKey {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(key, "key");
        }
    }
}
