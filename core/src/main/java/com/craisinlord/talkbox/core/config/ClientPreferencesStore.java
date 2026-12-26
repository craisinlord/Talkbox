package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.state.persist.AtomicFileWriter;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ClientPreferencesStore {
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Path file;
    private final Clock clock;
    private final List<String> warnings = new ArrayList<>();
    private Map<String, JsonElement> unknownKeys = Map.of();

    public ClientPreferencesStore(Path file) {
        this(file, Clock.systemUTC());
    }

    public ClientPreferencesStore(Path file, Clock clock) {
        this.file = Objects.requireNonNull(file, "file");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Path file() {
        return file;
    }

    public List<String> warnings() {
        return List.copyOf(warnings);
    }

    public ClientPreferences load() {
        warnings.clear();
        unknownKeys = Map.of();
        if (!Files.exists(file)) {
            return ClientPreferences.DEFAULTS;
        }
        try {
            JsonElement parsed = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8));
            if (!parsed.isJsonObject()) {
                return rejectCorrupt("not a JSON object");
            }
            ClientPreferencesCodec.Decoded decoded = ClientPreferencesCodec.fromJson(parsed.getAsJsonObject(), warnings);
            unknownKeys = new LinkedHashMap<>(decoded.unknownKeys());
            unknownKeys.keySet().forEach(key -> warnings.add("Unknown key '" + key + "' preserved"));
            return decoded.preferences();
        } catch (JsonParseException e) {
            return rejectCorrupt("invalid JSON: " + e.getMessage());
        } catch (CharacterCodingException e) {
            return rejectCorrupt("not UTF-8 text");
        } catch (IOException e) {
            warnings.add("Could not read " + file + ": " + e.getMessage() + "; using defaults");
            return ClientPreferences.DEFAULTS;
        }
    }

    public void save(ClientPreferences preferences) throws IOException {
        JsonObject json = ClientPreferencesCodec.toJson(preferences);
        unknownKeys.forEach((key, value) -> {
            if (!json.has(key)) {
                json.add(key, value.deepCopy());
            }
        });
        AtomicFileWriter.write(file, gson.toJson(json) + System.lineSeparator());
    }

    private ClientPreferences rejectCorrupt(String reason) {
        Path backup = file.resolveSibling(file.getFileName() + ".corrupt-" + STAMP.format(clock.instant()));
        try {
            Files.move(file, backup);
            warnings.add(file + " is " + reason + "; moved to " + backup.getFileName() + " and using defaults");
        } catch (IOException e) {
            warnings.add(file + " is " + reason + " and could not be backed up: " + e.getMessage() + "; using defaults");
        }
        return ClientPreferences.DEFAULTS;
    }
}
