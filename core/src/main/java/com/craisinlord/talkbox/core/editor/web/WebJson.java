package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.template.TemplateInstance;
import com.craisinlord.talkbox.core.npc.model.ModelStates;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

final class WebJson {
    private static final int MAX_SPEAKER_BYTES = 262_144;

    private WebJson() {}

    static JsonArray packs(List<EditorWorkspace.Pack> packs) {
        JsonArray array = new JsonArray();
        packs.forEach(pack -> array.add(pack(pack)));
        return array;
    }

    static JsonObject pack(EditorWorkspace.Pack pack) {
        JsonObject json = new JsonObject();
        json.addProperty("source", pack.source());
        json.addProperty("name", pack.name());
        json.addProperty("folder", pack.folder());
        json.addProperty("kind", pack.kind().name().toLowerCase(Locale.ROOT));
        json.addProperty("writable", pack.writable());
        json.addProperty("create", pack.create());
        json.addProperty("note", pack.note());
        return json;
    }

    static JsonObject reload(EditorWorkspace.Reload reload) {
        JsonObject json = new JsonObject();
        json.addProperty("ok", reload.ok());
        json.addProperty("message", reload.message());
        json.addProperty("kept", reload.kept());
        json.addProperty("refreshed", reload.refreshed());
        json.addProperty("ended", reload.ended());
        return json;
    }

    static String path(EditorFiles.Target target) {
        Path root = target.root();
        Path above = root.getNameCount() < 2 ? root : root.subpath(root.getNameCount() - 2, root.getNameCount());
        Path shown = above.isAbsolute() ? target.file() : above.resolve(root.relativize(target.file()));
        return shown.toString().replace('\\', '/');
    }

    static JsonArray problems(ContentSnapshot snapshot) {
        return problems(snapshot.problems().all(), snapshot);
    }

    static JsonArray problems(List<ContentProblems.Problem> problems, ContentSnapshot snapshot) {
        JsonArray array = new JsonArray();
        for (ContentProblems.Problem problem : problems) {
            JsonObject json = new JsonObject();
            json.addProperty("severity", problem.severity().name());
            json.addProperty("id", problem.file() == null ? null : problem.file().toString());
            json.addProperty("category", category(problem, snapshot));
            json.addProperty("location", problem.location() == null ? "" : problem.location());
            json.addProperty("message", problem.message());
            owner(problem, snapshot).ifPresent(npc -> {
                JsonObject owner = new JsonObject();
                owner.addProperty("category", ContentCategories.NPC);
                owner.addProperty("id", npc.toString());
                json.add("owner", owner);
            });
            array.add(json);
        }
        return array;
    }

    private static Optional<TbId> owner(ContentProblems.Problem problem, ContentSnapshot snapshot) {
        TbId id = problem.file();
        if (id == null || categories(id, snapshot).findAny().isPresent()) {
            return Optional.empty();
        }
        Optional<TemplateInstance> instance = snapshot.content().templates().instance(id);
        if (instance.isPresent()) {
            return Optional.of(instance.get().owner().id());
        }
        return snapshot.files().files(ContentCategories.NPC).keySet().stream()
                .filter(npc -> npc.namespace().equals(id.namespace()) && id.path().startsWith(npc.path() + '/'))
                .max(Comparator.comparingInt(npc -> npc.path().length()));
    }

    private static String category(ContentProblems.Problem problem, ContentSnapshot snapshot) {
        if (problem.category() != null || problem.file() == null) {
            return problem.category();
        }
        return categories(problem.file(), snapshot).findFirst().orElse(null);
    }

    private static Stream<String> categories(TbId id, ContentSnapshot snapshot) {
        return snapshot.files().categories().stream().filter(category -> snapshot.files().file(category, id).isPresent());
    }

    static JsonObject catalog(AssetFiles.Found found) {
        JsonObject json = new JsonObject();
        json.add("conditions", strings(TalkboxRegistries.CONDITIONS.ids()));
        json.add("actions", strings(TalkboxRegistries.ACTIONS.ids()));
        json.add("gestures", names(GestureCatalog.suggestions(), found.gestures()));
        json.add("emotes", names(EmoteCatalog.suggestions(), found.emotes()));
        Set<String> poses = new TreeSet<>(ModelStates.POSES);
        poses.add("stand");
        json.add("poses", strings(poses));
        json.add("categories", list(ContentCategories.ALL));
        JsonArray functions = new JsonArray();
        com.craisinlord.talkbox.core.logic.expr.FunctionRegistry registry = com.craisinlord.talkbox.core.logic.expr.FunctionRegistry.standard();
        for (String name : registry.names()) {
            registry.find(name).ifPresent(definition -> {
                JsonObject function = new JsonObject();
                function.addProperty("name", name);
                function.addProperty("min", definition.minArgs());
                function.addProperty("max", definition.maxArgs());
                functions.add(function);
            });
        }
        json.add("functions", functions);
        return json;
    }

    private static JsonArray names(Collection<String> builtIn, Collection<TbId> fromPacks) {
        Set<String> names = new TreeSet<>(builtIn);
        fromPacks.forEach(id -> names.add(id.toString()));
        return strings(names);
    }

    private static JsonArray strings(Collection<?> values) {
        return list(new TreeSet<>(values.stream().map(Object::toString).toList()));
    }

    private static JsonArray list(Collection<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    static JsonArray speakers(List<Path> assetPacks) {
        Map<TbId, Path> files = new TreeMap<>();
        assetPacks.forEach(pack -> files.putAll(AssetFiles.files(pack, AssetFiles.SPEAKERS)));
        JsonArray array = new JsonArray();
        files.forEach((id, file) -> {
            try {
                if (Files.size(file) <= MAX_SPEAKER_BYTES) {
                    JsonElement json = JsonParser.parseString(Files.readString(file));
                    if (json.isJsonObject()) {
                        array.add(speaker(id, json.getAsJsonObject()));
                    }
                }
            } catch (IOException | RuntimeException | StackOverflowError e) {
                array.add(speaker(id, new JsonObject()));
            }
        });
        return array;
    }

    private static JsonObject speaker(TbId id, JsonObject json) {
        JsonObject speaker = new JsonObject();
        speaker.addProperty("id", id.toString());
        JsonElement name = json.get("display_name");
        if (name != null && name.isJsonObject()) {
            JsonObject object = name.getAsJsonObject();
            name = object.has("text") ? object.get("text") : object.has("fallback") ? object.get("fallback") : object.get("translate");
        }
        speaker.add("name", isText(name) ? name : JsonNull.INSTANCE);
        speaker.add("color", isText(json.get("name_color")) ? json.get("name_color") : JsonNull.INSTANCE);
        JsonElement speed = json.get("text_speed");
        speaker.add("speed", speed != null && speed.isJsonPrimitive() && speed.getAsJsonPrimitive().isNumber() ? speed : JsonNull.INSTANCE);
        Set<String> moods = new TreeSet<>();
        moods(json.get("portraits"), moods);
        JsonElement voice = json.get("voice");
        moods(voice != null && voice.isJsonObject() ? voice.getAsJsonObject().get("moods") : null, moods);
        moods.removeAll(List.of("live", "face"));
        speaker.add("moods", strings(moods));
        return speaker;
    }

    private static void moods(JsonElement json, Set<String> into) {
        if (json != null && json.isJsonObject()) {
            into.addAll(new ArrayList<>(json.getAsJsonObject().keySet()));
        }
    }

    private static boolean isText(JsonElement json) {
        return json != null && json.isJsonPrimitive() && json.getAsJsonPrimitive().isString();
    }
}
