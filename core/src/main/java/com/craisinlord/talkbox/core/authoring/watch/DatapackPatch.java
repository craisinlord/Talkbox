package com.craisinlord.talkbox.core.authoring.watch;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentKey;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class DatapackPatch {
    public record Result(Map<String, Map<TbId, String>> json, int changed, List<String> notes) {}

    private DatapackPatch() {}

    public static Map<String, Map<TbId, String>> copy(Map<String, Map<TbId, String>> baseOrNull) {
        Map<String, Map<TbId, String>> copy = new LinkedHashMap<>();
        if (baseOrNull != null) {
            baseOrNull.forEach((category, files) -> copy.put(category, files == null ? new LinkedHashMap<>() : new LinkedHashMap<>(files)));
        }
        return copy;
    }

    public static Map<String, Map<TbId, String>> with(Map<String, Map<TbId, String>> baseOrNull, Map<ContentKey, String> files) {
        Map<String, Map<TbId, String>> copy = copy(baseOrNull);
        files.forEach((key, json) -> copy.computeIfAbsent(key.category(), category -> new LinkedHashMap<>()).put(key.id(), json));
        return copy;
    }

    public static Result apply(Map<String, Map<TbId, String>> base, ChangeBatch batch, Function<Path, Optional<String>> reader) {
        Map<String, Map<TbId, String>> copy = copy(base);
        List<String> notes = new ArrayList<>();
        int changed = 0;
        for (ContentChange change : batch.datapackFiles()) {
            Map<TbId, String> files = copy.computeIfAbsent(change.category(), key -> new LinkedHashMap<>());
            if (change.deleted()) {
                if (files.remove(change.id()) != null) {
                    changed++;
                }
                continue;
            }
            Optional<String> json = reader.apply(change.file());
            if (json.isEmpty()) {
                notes.add("Could not read " + change.file() + "; keeping the previous version");
                continue;
            }
            if (!json.get().equals(files.get(change.id()))) {
                files.put(change.id(), json.get());
                changed++;
            }
        }
        if (batch.structuralInDatapacks()) {
            notes.add("A world datapack folder was added, removed or renamed; run /reload so Minecraft re-reads the datapack list");
        }
        return new Result(copy, changed, notes);
    }
}
