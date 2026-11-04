package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

final class WebListing {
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
}
