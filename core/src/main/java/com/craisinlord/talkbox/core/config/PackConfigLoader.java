package com.craisinlord.talkbox.core.config;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

public final class PackConfigLoader {
    private PackConfigLoader() {
    }

    public record Result(PackConfig config, boolean created, List<String> warnings) {
        public Result {
            warnings = List.copyOf(warnings);
        }
    }

    public static Result load(Path file) {
        List<String> warnings = new ArrayList<>();
        if (!Files.exists(file)) {
            try {
                createDefaults(file);
                return new Result(PackConfig.DEFAULTS, true, warnings);
            } catch (FileAlreadyExistsException e) {
                return read(file, warnings);
            } catch (IOException e) {
                warnings.add("Could not create default config " + file + ": " + e.getMessage() + "; using defaults");
                return new Result(PackConfig.DEFAULTS, false, warnings);
            }
        }
        return read(file, warnings);
    }

    public static String defaultsJson() {
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(PackConfigCodec.toJson(PackConfig.DEFAULTS));
    }

    private static Result read(Path file, List<String> warnings) {
        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            warnings.add("Could not read " + file + ": " + e.getMessage() + "; using defaults");
            return new Result(PackConfig.DEFAULTS, false, warnings);
        }
        try {
            JsonElement parsed = JsonParser.parseString(text);
            if (!parsed.isJsonObject()) {
                warnings.add(file + " is not a JSON object; using defaults and leaving the file untouched");
                return new Result(PackConfig.DEFAULTS, false, warnings);
            }
            return new Result(PackConfigCodec.fromJson(parsed.getAsJsonObject(), warnings), false, warnings);
        } catch (JsonParseException e) {
            warnings.add(file + " is not valid JSON (" + e.getMessage() + "); using defaults and leaving the file untouched");
            return new Result(PackConfig.DEFAULTS, false, warnings);
        }
    }

    private static void createDefaults(Path file) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(file, defaultsJson() + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }
}
