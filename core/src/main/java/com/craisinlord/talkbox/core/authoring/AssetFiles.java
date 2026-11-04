package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class AssetFiles {
    public static final String SPEAKERS = "speakers";
    public static final String GESTURES = "gestures";
    public static final String EMOTES = "emotes";
    private static final String EXTENSION = ".json";
    private static final String ALIASES = "aliases";

    public record Found(Set<TbId> speakers, Set<TbId> gestures, Set<TbId> emotes) {
        public static final Found NONE = new Found(Set.of(), Set.of(), Set.of());

        public Found {
            speakers = Set.copyOf(speakers);
            gestures = Set.copyOf(gestures);
            emotes = Set.copyOf(emotes);
        }
    }

    private AssetFiles() {}

    public static Found inPacks(Collection<Path> packs) {
        Set<TbId> speakers = new TreeSet<>();
        Set<TbId> gestures = new TreeSet<>();
        Set<TbId> emotes = new TreeSet<>();
        for (Path pack : packs) {
            speakers.addAll(ids(pack, SPEAKERS));
            files(pack, GESTURES).forEach((id, file) -> {
                gestures.add(id);
                gestures.addAll(aliases(id, file));
            });
            emotes.addAll(ids(pack, EMOTES));
        }
        return new Found(speakers, gestures, emotes);
    }

    public static List<Path> packsIn(Path folder) {
        if (folder == null || !Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(folder)) {
            return children.filter(Files::isDirectory).sorted().collect(Collectors.toList());
        } catch (IOException | UncheckedIOException e) {
            return List.of();
        }
    }

    public static Set<TbId> ids(Path pack, String folder) {
        return new TreeSet<>(files(pack, folder).keySet());
    }

    public static Map<TbId, Path> files(Path pack, String folder) {
        Map<TbId, Path> found = new TreeMap<>();
        Path assets = pack.resolve("assets");
        if (!Files.isDirectory(assets)) {
            return found;
        }
        try (Stream<Path> namespaces = Files.list(assets)) {
            for (Path namespace : namespaces.filter(Files::isDirectory).collect(Collectors.toList())) {
                Path root = namespace.resolve("talkbox").resolve(folder);
                if (!Files.isDirectory(root)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(root)) {
                    for (Path file : files.filter(Files::isRegularFile).collect(Collectors.toList())) {
                        String relative = root.relativize(file).toString().replace('\\', '/');
                        if (relative.endsWith(EXTENSION)) {
                            TbId id = TbId.tryParse(relative.substring(0, relative.length() - EXTENSION.length()), namespace.getFileName().toString());
                            if (id != null) {
                                found.put(id, file);
                            }
                        }
                    }
                }
            }
        } catch (IOException | UncheckedIOException e) {
            return found;
        }
        return found;
    }

    private static Set<TbId> aliases(TbId gesture, Path file) {
        Set<TbId> aliases = new TreeSet<>();
        try {
            JsonElement json = JsonParser.parseString(Files.readString(file));
            JsonElement list = json.isJsonObject() ? json.getAsJsonObject().get(ALIASES) : null;
            if (list != null && list.isJsonArray()) {
                for (JsonElement alias : list.getAsJsonArray()) {
                    TbId id = alias.isJsonPrimitive() ? TbId.tryParse(alias.getAsString(), gesture.namespace()) : null;
                    if (id != null) {
                        aliases.add(id);
                    }
                }
            }
        } catch (IOException | RuntimeException | StackOverflowError e) {
            return aliases;
        }
        return aliases;
    }
}
