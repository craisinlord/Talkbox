package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.Fingerprints;
import com.craisinlord.talkbox.core.state.persist.AtomicFileWriter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

public final class EditorCopies {
    public static final String FILE = "copies.json";
    private static final String SOURCE = "source";
    private static final String HASH = "hash";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private final Path folder;
    private final Consumer<String> warn;
    private JsonObject entries;

    public EditorCopies(Path editorFolder, Consumer<String> warn) {
        this.folder = Objects.requireNonNull(editorFolder, "editorFolder");
        this.warn = Objects.requireNonNull(warn, "warn");
    }

    public void copied(ContentKey key, String source, String original) {
        JsonObject entry = new JsonObject();
        entry.addProperty(SOURCE, source);
        entry.addProperty(HASH, Fingerprints.of(original));
        entries().add(key.toString(), entry);
        try {
            AtomicFileWriter.write(folder.resolve(FILE), GSON.toJson(entries));
        } catch (IOException e) {
            warn.accept("Talkbox editor could not remember where a copy came from: " + e.getMessage());
        }
    }

    public boolean isStale(ContentKey key, String source, Map<String, Map<TbId, String>> datapacks) {
        JsonElement entry = source.equals(EditorSources.EDITOR_SOURCE) ? entries().get(key.toString()) : null;
        if (entry == null || !entry.isJsonObject() || !entry.getAsJsonObject().has(HASH)) {
            return false;
        }
        String original = datapacks.getOrDefault(key.category(), Map.of()).get(key.id());
        return original != null && !Fingerprints.of(original).equals(entry.getAsJsonObject().get(HASH).getAsString());
    }

    private JsonObject entries() {
        if (entries == null) {
            entries = new JsonObject();
            Path file = folder.resolve(FILE);
            if (Files.isRegularFile(file)) {
                try {
                    JsonElement json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
                    entries = json.isJsonObject() ? json.getAsJsonObject() : entries;
                } catch (IOException | RuntimeException e) {
                    warn.accept("Talkbox editor could not read " + FILE + ": " + e.getMessage());
                }
            }
        }
        return entries;
    }
}
