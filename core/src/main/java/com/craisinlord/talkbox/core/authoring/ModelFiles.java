package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.model.ModelAnimations;
import com.craisinlord.talkbox.core.npc.model.NpcModelDefinition;
import com.craisinlord.talkbox.core.npc.model.NpcModelParser;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class ModelFiles {
    private static final String EXTENSION = ".json";

    public record Model(NpcModelDefinition definition, ModelAnimations animations, List<String> problems) {
        public Model {
            problems = List.copyOf(problems);
        }
    }

    private ModelFiles() {}

    public static Map<TbId, Model> inPack(Path pack) {
        Map<TbId, Model> found = new TreeMap<>();
        Path assets = pack.resolve("assets");
        if (!Files.isDirectory(assets)) {
            return found;
        }
        try (Stream<Path> namespaces = Files.list(assets)) {
            for (Path namespace : namespaces.filter(Files::isDirectory).collect(Collectors.toList())) {
                collect(assets, namespace, found);
            }
        } catch (IOException | UncheckedIOException e) {
            return found;
        }
        return found;
    }

    public static Map<TbId, Model> inPacksFolder(Path folder) {
        Map<TbId, Model> found = new TreeMap<>();
        if (!Files.isDirectory(folder)) {
            return found;
        }
        try (Stream<Path> children = Files.list(folder)) {
            for (Path pack : children.filter(Files::isDirectory).sorted().collect(Collectors.toList())) {
                found.putAll(inPack(pack));
            }
        } catch (IOException | UncheckedIOException e) {
            return found;
        }
        return found;
    }

    private static void collect(Path assets, Path namespace, Map<TbId, Model> found) throws IOException {
        Path models = namespace.resolve("talkbox").resolve("models");
        if (!Files.isDirectory(models)) {
            return;
        }
        try (Stream<Path> files = Files.walk(models)) {
            for (Path file : files.filter(Files::isRegularFile).collect(Collectors.toList())) {
                String relative = models.relativize(file).toString().replace('\\', '/');
                if (!relative.endsWith(EXTENSION)) {
                    continue;
                }
                TbId id = TbId.tryParse(namespace.getFileName() + ":" + relative.substring(0, relative.length() - EXTENSION.length()), null);
                if (id != null && NpcModelParser.isDefinition(id)) {
                    found.put(id, read(assets, id, file));
                }
            }
        }
    }

    private static Model read(Path assets, TbId id, Path file) {
        ContentProblems problems = new ContentProblems();
        NpcModelDefinition definition;
        try {
            definition = NpcModelParser.parse(id, json(file), new ParseContext(id, "", problems));
        } catch (ContentException e) {
            return new Model(null, null, List.of(message(id, e.location(), e.rawMessage())));
        } catch (IOException | RuntimeException e) {
            return new Model(null, null, List.of("unreadable: " + e.getMessage()));
        }
        List<String> messages = new ArrayList<>();
        problems.all().forEach(problem -> messages.add(message(id, problem.location(), problem.message())));
        Path geometry = asset(assets, definition.geometry());
        boolean here = Files.isRegularFile(geometry);
        if (!here && Files.isDirectory(assets.resolve(definition.geometry().namespace()))) {
            messages.add("geometry file " + definition.geometry() + " was not found in this pack");
        }
        ModelAnimations animations = here ? animations(assets, definition, messages) : null;
        return new Model(definition, animations, messages);
    }

    private static String message(TbId id, String location, String message) {
        String place = location == null ? "" : location.startsWith(id.toString()) ? location.substring(id.toString().length()).trim() : location;
        return place.isEmpty() ? message : place + ": " + message;
    }

    private static ModelAnimations animations(Path assets, NpcModelDefinition definition, List<String> messages) {
        Path file = asset(assets, definition.animationFile());
        if (!Files.isRegularFile(file)) {
            if (definition.animationFileNamed() && Files.isDirectory(assets.resolve(definition.animationFile().namespace()))) {
                messages.add("animation file " + definition.animationFile() + " was not found in this pack");
                return null;
            }
            return definition.animationFileNamed() ? null : new ModelAnimations(definition, List.of());
        }
        ModelAnimations animations;
        try {
            JsonElement list = json(file).get("animations");
            animations = new ModelAnimations(definition,
                    list != null && list.isJsonObject() ? list.getAsJsonObject().keySet() : Collections.<String>emptySet());
        } catch (IOException | RuntimeException e) {
            messages.add("animation file " + definition.animationFile() + " is unreadable: " + e.getMessage());
            return null;
        }
        missing(definition.animations(), "animations", animations, messages);
        missing(definition.gestures(), "gestures", animations, messages);
        return animations;
    }

    private static void missing(Map<String, String> named, String field, ModelAnimations animations, List<String> messages) {
        for (Map.Entry<String, String> entry : named.entrySet()) {
            if (!ModelAnimations.NONE.equals(entry.getValue()) && animations.find(entry.getValue()).isEmpty()) {
                messages.add(field + "." + entry.getKey() + ": the animation file has no '" + entry.getValue() + "' (it has "
                        + String.join(", ", new TreeSet<>(animations.names())) + ")");
            }
        }
    }

    private static Path asset(Path assets, TbId id) {
        return assets.resolve(id.namespace()).resolve(id.path());
    }

    private static JsonObject json(Path file) throws IOException {
        JsonElement element = JsonParser.parseString(Files.readString(file));
        if (!element.isJsonObject()) {
            throw new JsonParseException("not a JSON object");
        }
        return element.getAsJsonObject();
    }
}
