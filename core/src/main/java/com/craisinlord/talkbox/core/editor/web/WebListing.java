package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

final class WebListing {
    private static final long MAX_ASSET_BYTES = 262_144;
    private static final List<String> ASSET_FOLDERS = List.of("speakers", "themes", "cameras", "gestures", "emotes", "models", "styles");
    private static final int MAX_SENT = 4;

    private record Place(String source, ContentKey key) {}

    private record Revision(String text, String revision) {}

    private final Map<String, Map<Place, String>> sent = new LinkedHashMap<>();
    private final String run = Long.toHexString(System.nanoTime());
    private Map<Place, Revision> revisions = Map.of();
    private int count;

    void addTo(JsonObject json, WebContent.Loaded now, String sinceOrNull) {
        Map<Place, String> before = sinceOrNull == null ? Map.of() : sent.getOrDefault(sinceOrNull, Map.of());
        Map<Place, Revision> current = new HashMap<>();
        Map<Place, String> listed = new HashMap<>();
        JsonArray files = new JsonArray();
        for (ContentSource source : now.snapshot().sources()) {
            for (ContentFile file : source.files(new ContentProblems())) {
                Place place = new Place(source.name(), new ContentKey(file.category(), file.id()));
                Optional<String> text = WebFiles.read(file);
                String revision = text.map(read -> revision(place, read, current)).orElse("");
                JsonObject entry = file(now, place, file, text, revision);
                if (revision.isEmpty() || !revision.equals(before.get(place))) {
                    entry.addProperty("text", text.orElse(""));
                }
                listed.put(place, revision);
                files.add(entry);
            }
        }
        List<Path> assetPacks = new ArrayList<>(now.frame().assetPacks());
        assetPacks.sort(Comparator.comparing(pack -> !assetSource(now.frame(), pack).startsWith("resources/")));
        Set<ContentKey> taken = new HashSet<>();
        for (Path pack : assetPacks) {
            String source = assetSource(now.frame(), pack);
            for (Map.Entry<ContentKey, Path> found : assetFiles(pack).entrySet()) {
                ContentKey key = found.getKey();
                Place place = new Place(source, key);
                String text;
                try {
                    if (Files.size(found.getValue()) > MAX_ASSET_BYTES) continue;
                    text = Files.readString(found.getValue());
                } catch (IOException | RuntimeException e) {
                    continue;
                }
                String revision = revision(place, text, current);
                JsonObject entry = assetFile(now, place, found.getValue(), Optional.of(text), revision, taken.add(key));
                if (revision.isEmpty() || !revision.equals(before.get(place))) entry.addProperty("text", text);
                listed.put(place, revision);
                files.add(entry);
            }
        }
        revisions = current;
        while (sent.size() >= MAX_SENT) {
            sent.remove(sent.keySet().iterator().next());
        }
        String name = run + '-' + ++count;
        sent.put(name, listed);
        json.addProperty("sent", name);
        json.add("files", files);
    }

    private String revision(Place place, String text, Map<Place, Revision> current) {
        Revision known = revisions.get(place);
        if (known == null || !known.text().equals(text)) {
            known = new Revision(text, revision(text));
        }
        current.put(place, known);
        return known.revision();
    }

    private static String revision(String text) {
        try {
            return EditorFiles.revision(text);
        } catch (EditorFileException e) {
            return "";
        }
    }

    private static JsonObject file(WebContent.Loaded now, Place place, ContentFile file, Optional<String> text, String revision) {
        ContentKey key = place.key();
        JsonObject json = new JsonObject();
        json.addProperty("category", key.category());
        json.addProperty("id", key.id().toString());
        json.addProperty("source", place.source());
        json.addProperty("winner", now.snapshot().file(key).map(winner -> winner.sourceName().equals(file.sourceName())).orElse(false));
        json.addProperty("revision", revision);
        EditorSources.Access access = text.isPresent() ? now.frame().listed().access(place.source(), key, text.get()) : null;
        boolean writable = access != null && access.writable();
        json.addProperty("path", writable && !access.copy() ? WebJson.path(access.target())
                : place.source() + "/data/" + key.id().namespace() + "/talkbox/" + key.category() + '/' + key.id().path() + ".json");
        if (!writable) {
            json.add("save", JsonNull.INSTANCE);
            json.addProperty("note", text.isEmpty() ? "The file could not be read"
                    : access == null || access.problem().isEmpty() ? "This file cannot be changed here" : access.problem());
            return json;
        }
        JsonObject save = new JsonObject();
        save.addProperty("source", access.target().source());
        save.addProperty("base", access.copy() ? EditorFiles.ABSENT : revision);
        save.addProperty("copy", access.copy());
        save.addProperty("path", WebJson.path(access.target()));
        json.add("save", save);
        json.addProperty("note", "");
        return json;
    }

    private static Map<ContentKey, Path> assetFiles(Path pack) {
        Map<ContentKey, Path> found = new LinkedHashMap<>();
        Path assets = pack.resolve("assets");
        try (Stream<Path> namespaces = Files.list(assets)) {
            for (Path namespace : namespaces.filter(x -> Files.isDirectory(x, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                String ns = namespace.getFileName().toString();
                for (String folder : ASSET_FOLDERS) {
                    Path root = namespace.resolve("talkbox").resolve(folder);
                    if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) continue;
                    try (Stream<Path> paths = Files.walk(root)) {
                        for (Path path : paths.filter(x -> Files.isRegularFile(x, LinkOption.NOFOLLOW_LINKS) && x.toString().endsWith(".json")).sorted().toList()) {
                            String relative = root.relativize(path).toString().replace('\\', '/');
                            TbId id = TbId.tryParse(ns + ':' + relative.substring(0, relative.length() - 5), null);
                            if (id != null) found.put(new ContentKey("asset:" + folder, id), path);
                        }
                    }
                }
                Path lang = namespace.resolve("lang");
                if (!Files.isDirectory(lang, LinkOption.NOFOLLOW_LINKS)) continue;
                try (Stream<Path> paths = Files.list(lang)) {
                    for (Path path : paths.filter(x -> Files.isRegularFile(x, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                        String name = path.getFileName().toString();
                        if (!name.matches("[a-z]{2,3}_[a-z]{2,4}\\.json")) continue;
                        TbId id = TbId.tryParse(ns + ':' + name.substring(0, name.length() - 5), null);
                        if (id != null) found.put(new ContentKey("asset:lang", id), path);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            return found;
        }
        return found;
    }

    private static JsonObject assetFile(WebContent.Loaded now, Place place, Path path, Optional<String> text, String revision, boolean winner) {
        ContentKey key = place.key();
        JsonObject json = new JsonObject();
        json.addProperty("category", key.category());
        json.addProperty("id", key.id().toString());
        json.addProperty("source", place.source());
        json.addProperty("winner", winner);
        json.addProperty("revision", revision);
        EditorSources.Access access = text.isPresent() ? now.frame().listed().access(place.source(), key, text.get()) : null;
        boolean writable = access != null && access.writable();
        json.addProperty("path", writable ? WebJson.path(access.target()) : path.toString().replace('\\', '/'));
        if (!writable) {
            json.add("save", JsonNull.INSTANCE);
            json.addProperty("note", text.isEmpty() ? "The file could not be read" : access == null || access.problem().isEmpty() ? "This file cannot be changed here" : access.problem());
            return json;
        }
        JsonObject save = new JsonObject();
        save.addProperty("source", access.target().source());
        save.addProperty("base", access.copy() ? EditorFiles.ABSENT : revision);
        save.addProperty("copy", access.copy());
        save.addProperty("path", WebJson.path(access.target()));
        json.add("save", save);
        json.addProperty("note", "");
        return json;
    }

    static String assetSource(EditorWorkspace.Frame frame, Path assetPack) {
        Optional<EditorWorkspace.Pack> known = packAt(frame, assetPack);
        if (known.isPresent() && known.get().kind() == EditorWorkspace.Kind.FILES) return known.get().source();
        String name = assetPack.getFileName() == null ? "" : assetPack.getFileName().toString();
        String parent = assetPack.getParent() == null || assetPack.getParent().getFileName() == null ? "" : assetPack.getParent().getFileName().toString();
        if (parent.equals("packs")) return "global/" + name;
        if (parent.equals("dev")) return "dev/" + name;
        if (parent.equals("resourcepacks")) return "resources/" + name;
        return known.map(EditorWorkspace.Pack::source).orElse("readonly/" + name);
    }

    private static Optional<EditorWorkspace.Pack> packAt(EditorWorkspace.Frame frame, Path assetPack) {
        String path = assetPack.toAbsolutePath().normalize().toString();
        return frame.packs().stream().filter(pack -> pack.folder() != null && Path.of(pack.folder()).toAbsolutePath().normalize().toString().equals(path))
                .findFirst();
    }
}
