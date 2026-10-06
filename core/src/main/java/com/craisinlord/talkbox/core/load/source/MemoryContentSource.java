package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class MemoryContentSource implements ContentSource {
    private final String name;
    private final List<ContentFile> files;

    private MemoryContentSource(String name, List<ContentFile> files) {
        this.name = name;
        this.files = List.copyOf(files);
    }

    public static Builder builder(String name) {
        return new Builder(name);
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<ContentFile> files(ContentProblems problems) {
        return files;
    }

    public static final class Builder {
        private final String name;
        private final List<ContentFile> files = new ArrayList<>();

        private Builder(String name) {
            this.name = Objects.requireNonNull(name, "name");
        }

        public Builder add(String category, TbId id, String json) {
            files.add(ContentFile.of(id, category, name, json));
            return this;
        }

        public Builder add(String category, String id, String json) {
            return add(category, TbId.parse(id), json);
        }

        public MemoryContentSource build() {
            return new MemoryContentSource(name, files);
        }
    }
}
