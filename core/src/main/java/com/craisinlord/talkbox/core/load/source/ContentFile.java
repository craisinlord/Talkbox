package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;
import java.util.function.Supplier;

public record ContentFile(TbId id, String category, String sourceName, Supplier<String> json) {
    public ContentFile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(sourceName, "sourceName");
        Objects.requireNonNull(json, "json");
    }

    public static ContentFile of(TbId id, String category, String sourceName, String json) {
        Objects.requireNonNull(json, "json");
        return new ContentFile(id, category, sourceName, () -> json);
    }

    public String read() {
        return json.get();
    }

    @Override
    public String toString() {
        return category + " " + id + " (" + sourceName + ")";
    }
}
