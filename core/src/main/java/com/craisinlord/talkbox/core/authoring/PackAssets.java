package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

public final class PackAssets {
    public static final String SPEAKER_CATEGORY = "speaker";
    private static final String EXTENSION = ".json";

    private final Map<String, Map<String, String>> languages = new TreeMap<>();
    private final Map<ContentKey, String> speakers = new TreeMap<>();
    private final List<String> unreadable = new ArrayList<>();

    private PackAssets() {}

    public static PackAssets empty() {
        return new PackAssets();
    }

    public static PackAssets of(Map<String, Map<String, String>> languages) {
        PackAssets assets = new PackAssets();
        languages.forEach((code, entries) -> assets.languages.put(code, new TreeMap<>(entries)));
        return assets;
    }

    public Map<String, Map<String, String>> languages() {
        return languages;
    }

    public Map<ContentKey, String> speakers() {
        return speakers;
    }

    public List<String> unreadable() {
        return unreadable;
    }

    public PackAssets addPack(Path pack) {
        for (Path namespace : children(pack.resolve("assets"))) {
            if (!Files.isDirectory(namespace)) {
                continue;
            }
            for (Path file : children(namespace.resolve("lang"))) {
                String name = file.getFileName().toString();
                if (name.endsWith(EXTENSION) && Files.isRegularFile(file)) {
                    language(file, name.substring(0, name.length() - EXTENSION.length()).toLowerCase(Locale.ROOT));
                }
            }
            speakers(namespace);
        }
        return this;
    }

    public PackAssets addPacksFolder(Path folder) {
        for (Path pack : children(folder)) {
            if (Files.isDirectory(pack)) {
                addPack(pack);
            }
        }
        return this;
    }

    private void language(Path file, String code) {
        try {
            JsonObject json = JsonParser.parseString(read(file)).getAsJsonObject();
            Map<String, String> entries = languages.computeIfAbsent(code, key -> new TreeMap<>());
            for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
                if (entry.getValue().isJsonPrimitive()) {
                    entries.put(entry.getKey(), entry.getValue().getAsString());
                }
            }
        } catch (IOException | RuntimeException e) {
            unreadable.add(file.toString().replace('\\', '/'));
        }
    }

    private void speakers(Path namespace) {
        Path folder = namespace.resolve("talkbox").resolve("speakers");
        if (!Files.isDirectory(folder)) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(Files::isRegularFile).sorted().toList()) {
                String relative = folder.relativize(file).toString().replace('\\', '/');
                TbId id = relative.endsWith(EXTENSION)
                        ? TbId.tryParse(relative.substring(0, relative.length() - EXTENSION.length()), namespace.getFileName().toString()) : null;
                if (id != null) {
                    speakers.put(new ContentKey(SPEAKER_CATEGORY, id), read(file));
                }
            }
        } catch (IOException | UncheckedIOException e) {
            unreadable.add(folder.toString().replace('\\', '/'));
        }
    }

    private static List<Path> children(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> found = Files.list(folder)) {
            return found.sorted().toList();
        } catch (IOException | UncheckedIOException e) {
            return List.of();
        }
    }

    private static String read(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        return text.startsWith("﻿") ? text.substring(1) : text;
    }
}
