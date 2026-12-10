package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.editor.server.EditorValidator;
import com.craisinlord.talkbox.core.editor.server.PackSource;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class WebSave {
    private record Planned(WebChange change, EditorSources.Access access, String before, String revision, String copiedFrom, String original) {
        boolean unchanged() {
            return Objects.equals(before, change.text());
        }
    }

    private record Origin(EditorSources.Access access, String copiedFrom, String original) {}

    private final EditorWorkspace workspace;
    private final WebContent content;

    WebSave(EditorWorkspace workspace, WebContent content) {
        this.workspace = workspace;
        this.content = content;
    }

    JsonObject run(List<WebChange> changes, boolean force) throws WebException {
        content.forget();
        WebContent.Loaded now = content.now();
        List<Planned> planned = new ArrayList<>();
        JsonArray conflicts = new JsonArray();
        for (WebChange change : changes) {
            change.requireJson();
            plan(now, change, planned, conflicts);
        }
        JsonObject json = new JsonObject();
        if (!conflicts.isEmpty()) {
            json.addProperty("status", "conflict");
            json.add("conflicts", conflicts);
            return json;
        }
        ContentSnapshot after = content.with(now, changes);
        List<ContentProblems.Problem> added = EditorValidator.added(now.snapshot().problems(), after.problems());
        if (!force && added.stream().anyMatch(problem -> problem.severity() == ContentProblems.Severity.ERROR)) {
            json.addProperty("status", "errors");
            json.add("added", WebJson.problems(added, after));
            return json;
        }
        write(json, now.frame().files(), planned);
        content.forget();
        try {
            after = content.now().snapshot();
        } catch (WebException e) {
            json.addProperty("message", e.getMessage());
        }
        json.addProperty("revision", workspace.revision());
        json.add("problems", WebJson.problems(after));
        return json;
    }

    private void plan(WebContent.Loaded now, WebChange change, List<Planned> planned, JsonArray conflicts) throws WebException {
        try {
            Origin origin = origin(now, change);
            EditorSources.Access access = origin.access();
            if (!access.writable()) {
                throw change.refused(access.problem().isEmpty() ? "its pack is read-only" : access.problem());
            }
            if (change.deletes() && access.datapack()) {
                throw change.refused("files in world datapacks cannot be removed here");
            }
            EditorFiles files = now.frame().files();
            String revision = files.revision(access.target());
            String before = revision.equals(EditorFiles.ABSENT) ? null : files.read(access.target()).text();
            if (!revision.equals(change.base())) {
                JsonObject conflict = change.json();
                conflict.addProperty("text", before);
                conflict.addProperty("revision", revision);
                conflicts.add(conflict);
                return;
            }
            if (!change.deletes()) {
                files.check(change.text());
            }
            planned.add(new Planned(change, access, before, revision, origin.copiedFrom(), origin.original()));
        } catch (EditorFileException e) {
            throw change.refused(e.getMessage());
        }
    }

    private static Origin origin(WebContent.Loaded now, WebChange change) throws WebException, EditorFileException {
        ContentKey key = change.key();
        Optional<ContentFile> existing = WebFiles.in(now.snapshot(), change.source(), key);
        if (existing.isPresent()) {
            EditorSources.Access access = now.frame().access().access(change.source(), key, WebFiles.read(existing.get()).orElse(""));
            if (access.writable() && access.copy()) {
                throw change.refused("its pack is read-only");
            }
            return new Origin(access, null, null);
        }
        Optional<ContentFile> winner = now.snapshot().file(key).filter(file -> !file.sourceName().equals(EditorSources.EDITOR_SOURCE));
        if (change.source().equals(EditorSources.EDITOR_SOURCE) && winner.isPresent() && !change.deletes()) {
            String original = WebFiles.read(winner.get()).orElse("");
            EditorSources.Access access = now.frame().access().access(winner.get().sourceName(), key, original);
            if (!access.copy()) {
                throw change.refused("the original can be changed itself");
            }
            return new Origin(access, winner.get().sourceName(), original);
        }
        if (now.frame().pack(change.source()).filter(EditorWorkspace.Pack::create).isEmpty()) {
            throw change.refused("nothing can be added to that pack");
        }
        return new Origin(new EditorSources.Access(now.frame().creator().create(change.source(), key), false, false, ""), null, null);
    }

    private void write(JsonObject json, EditorFiles files, List<Planned> planned) {
        List<Planned> order = new ArrayList<>(planned);
        order.removeIf(Planned::unchanged);
        order.sort(Comparator.comparing(each -> each.change().deletes()));
        List<EditorWorkspace.Written> written = new ArrayList<>();
        json.addProperty("status", "saved");
        for (Planned each : order) {
            try {
                written.add(write(files, each));
            } catch (EditorFileException e) {
                json.addProperty("status", "failed");
                json.addProperty("message", e.getMessage());
                break;
            }
        }
        json.add("saved", saved(planned, written));
        json.add("reload", written.isEmpty() ? JsonNull.INSTANCE : reload(written));
    }

    private EditorWorkspace.Written write(EditorFiles files, Planned each) throws EditorFileException {
        EditorFiles.Target target = each.access().target();
        long now = System.currentTimeMillis();
        String revision = EditorFiles.ABSENT;
        if (each.change().deletes()) {
            files.delete(target, each.revision(), workspace.author(), now);
        } else {
            revision = files.write(target, each.change().text(), each.revision(), workspace.author(), now);
        }
        return new EditorWorkspace.Written(target, each.copiedFrom(), each.original(), each.access().datapack(), each.change().text(),
                each.revision(), revision);
    }

    private JsonElement reload(List<EditorWorkspace.Written> written) {
        try {
            boolean assets = written.stream().anyMatch(file -> PackSource.isAsset(file.target().key()));
            if (assets && workspace.mode().equals("files")) {
                JsonObject result = new JsonObject();
                result.addProperty("ok", true);
                result.addProperty("message", "Press F3+T in game to reload resources.");
                result.addProperty("kept", 0);
                result.addProperty("refreshed", 0);
                result.addProperty("ended", 0);
                return result;
            }
            return workspace.written(written).<JsonElement>map(WebJson::reload).orElse(JsonNull.INSTANCE);
        } catch (WebException e) {
            return WebJson.reload(new EditorWorkspace.Reload(false, "The files are saved. " + e.getMessage(), 0, 0, 0));
        }
    }

    private static JsonArray saved(List<Planned> planned, List<EditorWorkspace.Written> written) {
        JsonArray saved = new JsonArray();
        for (Planned each : planned) {
            Optional<String> revision = each.unchanged() ? Optional.of(each.revision())
                    : written.stream().filter(done -> done.target().equals(each.access().target())).map(EditorWorkspace.Written::revision).findFirst();
            revision.ifPresent(done -> {
                JsonObject entry = each.change().json();
                entry.addProperty("revision", done);
                saved.add(entry);
            });
        }
        return saved;
    }
}
