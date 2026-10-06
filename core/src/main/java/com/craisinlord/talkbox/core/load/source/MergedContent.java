package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentKey;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

public final class MergedContent {
    private final Map<String, Map<TbId, ContentFile>> byCategory;

    private MergedContent(Map<String, Map<TbId, ContentFile>> byCategory) {
        Map<String, Map<TbId, ContentFile>> copy = new TreeMap<>();
        byCategory.forEach((category, files) -> copy.put(category, Collections.unmodifiableMap(new TreeMap<>(files))));
        this.byCategory = Collections.unmodifiableMap(copy);
    }

    public static MergedContent merge(List<? extends ContentSource> sources, ContentProblems problems) {
        Map<String, Map<TbId, ContentFile>> merged = new TreeMap<>();
        for (ContentSource source : sources) {
            List<ContentFile> files;
            try {
                files = source.files(problems);
            } catch (RuntimeException e) {
                problems.error(null, source.name(), "Could not list content: " + e.getMessage());
                continue;
            }
            for (ContentFile file : files) {
                Map<TbId, ContentFile> category = merged.computeIfAbsent(file.category(), key -> new TreeMap<>());
                ContentFile previous = category.put(file.id(), file);
                if (previous != null) {
                    problems.of(file.category()).info(file.id(), "", file.category() + " from '" + file.sourceName() + "' overrides the one from '" + previous.sourceName() + "'");
                }
            }
        }
        return new MergedContent(merged);
    }

    public Set<String> categories() {
        return byCategory.keySet();
    }

    public Map<TbId, ContentFile> files(String category) {
        return byCategory.getOrDefault(category, Map.of());
    }

    public Optional<ContentFile> file(String category, TbId id) {
        return Optional.ofNullable(files(category).get(id));
    }

    public Set<ContentKey> keys() {
        Set<ContentKey> keys = new HashSet<>();
        byCategory.forEach((category, files) -> files.keySet().forEach(id -> keys.add(new ContentKey(category, id))));
        return keys;
    }

    public int size() {
        return byCategory.values().stream().mapToInt(Map::size).sum();
    }
}
