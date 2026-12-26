package com.craisinlord.talkbox.core.state.persist;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class DocumentFiles {
    public static final String SENTINEL_KEY = "talkbox";
    public static final String SCHEMA_KEY = "schema";
    public static final String KIND_KEY = "kind";
    public static final String CORRUPT_LABEL = "corrupt";
    public static final String UNSUPPORTED_LABEL = "unsupported";

    private record Parsed(ReadResult.Loaded loaded, StorageEvent.Type type, String label, String reason) {
        static Parsed corrupt(String reason) {
            return new Parsed(null, StorageEvent.Type.CORRUPT_BACKED_UP, CORRUPT_LABEL, reason);
        }
    }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private final Gson gson = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final Clock clock;
    private final StorageListener listener;

    public DocumentFiles(Clock clock, StorageListener listener) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.listener = Objects.requireNonNull(listener, "listener");
    }

    public String serialize(DocumentKind kind, JsonObject body) {
        JsonObject document = new JsonObject();
        document.addProperty(SENTINEL_KEY, true);
        document.addProperty(SCHEMA_KEY, kind.currentSchema());
        document.addProperty(KIND_KEY, kind.name());
        for (Map.Entry<String, JsonElement> entry : body.entrySet()) {
            if (!isEnvelopeKey(entry.getKey())) {
                document.add(entry.getKey(), entry.getValue());
            }
        }
        return gson.toJson(document);
    }

    public ReadResult read(Path file, DocumentKind kind) {
        if (!Files.exists(file)) {
            return new ReadResult.Missing();
        }
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            listener.onEvent(StorageEvent.failure(StorageEvent.Type.READ_FAILED, file, "Could not read file", e));
            throw new StorageException("Could not read " + file, e);
        }
        Parsed parsed = parse(text, kind);
        if (parsed.loaded() == null) {
            return reject(file, parsed.type(), parsed.label(), parsed.reason());
        }
        ReadResult.Loaded loaded = parsed.loaded();
        if (loaded.migrated()) {
            listener.onEvent(StorageEvent.of(StorageEvent.Type.MIGRATED, file,
                    "Migrated schema " + loaded.originalSchema() + " -> " + loaded.currentSchema()));
        }
        return loaded;
    }

    public Optional<ReadResult.Loaded> readText(String text, DocumentKind kind) {
        return Optional.ofNullable(parse(text, kind).loaded());
    }

    public Optional<ReadResult.Loaded> readBackup(Path file, DocumentKind kind) {
        Path backup = AtomicFileWriter.backupFile(file);
        if (!Files.isRegularFile(backup)) {
            return Optional.empty();
        }
        Parsed parsed;
        try {
            parsed = parse(Files.readString(backup, StandardCharsets.UTF_8), kind);
        } catch (IOException e) {
            listener.onEvent(StorageEvent.failure(StorageEvent.Type.READ_FAILED, backup, "Could not read backup", e));
            return Optional.empty();
        }
        if (parsed.loaded() == null) {
            listener.onEvent(StorageEvent.of(StorageEvent.Type.INVALID_DATA, backup, "Backup is not usable: " + parsed.reason()));
            return Optional.empty();
        }
        return Optional.of(parsed.loaded());
    }

    private static Parsed parse(String text, DocumentKind kind) {
        if (text.isBlank()) {
            return Parsed.corrupt("File is empty");
        }
        JsonObject document;
        try {
            JsonElement parsed = JsonParser.parseString(text);
            if (!parsed.isJsonObject()) {
                return Parsed.corrupt("Top-level JSON is not an object");
            }
            document = parsed.getAsJsonObject();
        } catch (JsonParseException e) {
            return Parsed.corrupt("Malformed JSON: " + e.getMessage());
        }
        if (!isTrue(document.get(SENTINEL_KEY))) {
            return Parsed.corrupt("Missing \"talkbox\": true sentinel");
        }
        String storedKind = stringOrNull(document.get(KIND_KEY));
        if (storedKind != null && !storedKind.equals(kind.name())) {
            return Parsed.corrupt("Expected kind '" + kind.name() + "' but found '" + storedKind + "'");
        }
        Integer schema = intOrNull(document.get(SCHEMA_KEY));
        if (schema == null || schema < 1) {
            return Parsed.corrupt("Missing or invalid \"schema\"");
        }
        if (schema > kind.currentSchema()) {
            return new Parsed(null, StorageEvent.Type.UNSUPPORTED_SCHEMA, UNSUPPORTED_LABEL,
                    "Schema " + schema + " is newer than supported schema " + kind.currentSchema());
        }
        JsonObject upgraded;
        try {
            upgraded = kind.migrations().upgrade(document, schema);
        } catch (RuntimeException e) {
            return Parsed.corrupt("Migration from schema " + schema + " failed: " + e.getMessage());
        }
        return new Parsed(new ReadResult.Loaded(upgraded, schema, kind.currentSchema()), null, null, null);
    }

    public Path quarantine(Path file, StorageEvent.Type type, String label, String reason) {
        Path backup = backupPath(file, label);
        try {
            Files.move(file, backup);
        } catch (IOException e) {
            listener.onEvent(StorageEvent.failure(StorageEvent.Type.READ_FAILED, file, "Could not back up rejected file: " + reason, e));
            throw new StorageException("Could not back up rejected file " + file, e);
        }
        listener.onEvent(StorageEvent.backedUp(type, file, backup, reason));
        return backup;
    }

    private ReadResult reject(Path file, StorageEvent.Type type, String label, String reason) {
        Path backup = quarantine(file, type, label, reason);
        return new ReadResult.Rejected(StorageEvent.backedUp(type, file, backup, reason));
    }

    private Path backupPath(Path file, String label) {
        String base = file.getFileName() + "." + label + "-" + STAMP.format(clock.instant());
        Path candidate = file.resolveSibling(base);
        for (int attempt = 1; Files.exists(candidate); attempt++) {
            candidate = file.resolveSibling(base + "-" + attempt);
        }
        return candidate;
    }

    private static boolean isEnvelopeKey(String key) {
        return key.equals(SENTINEL_KEY) || key.equals(SCHEMA_KEY) || key.equals(KIND_KEY);
    }

    private static boolean isTrue(JsonElement element) {
        return element instanceof JsonPrimitive primitive && primitive.isBoolean() && primitive.getAsBoolean();
    }

    private static String stringOrNull(JsonElement element) {
        return element instanceof JsonPrimitive primitive && primitive.isString() ? primitive.getAsString() : null;
    }

    private static Integer intOrNull(JsonElement element) {
        if (element instanceof JsonPrimitive primitive && primitive.isNumber()) {
            double value = primitive.getAsDouble();
            if (value == Math.rint(value) && value >= Integer.MIN_VALUE && value <= Integer.MAX_VALUE) {
                return (int) value;
            }
        }
        return null;
    }
}
