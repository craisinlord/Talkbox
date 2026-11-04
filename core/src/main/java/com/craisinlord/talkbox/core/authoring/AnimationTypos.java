package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.registry.Registry;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

final class AnimationTypos {
    private static final int MAX_DISTANCE = 3;

    private AnimationTypos() {}

    static Map<TbId, List<RawRefs.Use>> missing(Map<TbId, List<RawRefs.Use>> used, Set<TbId> files, Registry<?> addons) {
        Map<TbId, List<RawRefs.Use>> missing = new TreeMap<>(used);
        missing.keySet().removeIf(id -> files.contains(id) || addons.contains(id));
        return missing;
    }

    static int warn(RawRefs refs, AssetFiles.Found files, ContentProblems problems) {
        return warn("gesture", missing(refs.gestures(), files.gestures(), AddonTypes.GESTURES), files.gestures(), problems)
                + warn("emote", missing(refs.emotes(), files.emotes(), AddonTypes.EMOTES), files.emotes(), problems);
    }

    private static int warn(String kind, Map<TbId, List<RawRefs.Use>> missing, Set<TbId> files, ContentProblems problems) {
        int added = 0;
        Map<String, List<String>> byNamespace = files.stream()
                .collect(Collectors.groupingBy(TbId::namespace, Collectors.mapping(TbId::toString, Collectors.toList())));
        for (Map.Entry<TbId, List<RawRefs.Use>> entry : missing.entrySet()) {
            String id = entry.getKey().toString();
            List<String> near = byNamespace.getOrDefault(entry.getKey().namespace(), List.of()).stream()
                    .filter(file -> Math.abs(file.length() - id.length()) <= MAX_DISTANCE).toList();
            String closest = Suggestions.closest(id, near);
            if (closest == null) {
                continue;
            }
            for (RawRefs.Use use : entry.getValue()) {
                problems.of(use.file().category()).warning(use.file().id(), use.location(), "There is no file for the " + kind + " '" + entry.getKey() + "'; did you mean '" + closest + "'?");
                added++;
            }
        }
        return added;
    }
}
