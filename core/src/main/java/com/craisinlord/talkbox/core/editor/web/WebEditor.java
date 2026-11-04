package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.load.Fingerprints;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class WebEditor {
    @FunctionalInterface
    private interface Call {
        JsonObject answer(byte[] body) throws WebException;
    }

    @FunctionalInterface
    private interface Action {
        EditorWorkspace.Reply run(WebBody body) throws WebException;
    }

    private final EditorWorkspace workspace;
    private final WebContent content;
    private final WebListing listing = new WebListing();
    private final WebSave save;
    private final Map<String, Call> calls;

    WebEditor(EditorWorkspace workspace) {
        this.workspace = Objects.requireNonNull(workspace, "workspace");
        this.content = new WebContent(workspace);
        this.save = new WebSave(workspace, content);
        this.calls = Map.ofEntries(
                Map.entry("GET state", body -> state()),
                Map.entry("GET workspace", body -> workspace(null)),
                Map.entry("POST workspace", body -> workspace(WebBody.of(body).textOrNull("since"))),
                Map.entry("POST check", body -> check(WebBody.of(body))),
                Map.entry("POST save", body -> save(WebBody.of(body))),
                Map.entry("POST pack", body -> pack(WebBody.of(body))),
                Map.entry("POST play", action(body -> workspace.play(body.id("dialogue"), body.textOrNull("node")))),
                Map.entry("POST summon", action(body -> workspace.summon(body.id("npc")))),
                Map.entry("POST talk", action(body -> workspace.talk(body.id("npc")))));
    }

    WebResponse answer(String method, String path, byte[] body) throws WebException {
        Call call = calls.get(method + ' ' + path);
        if (call == null) {
            throw new WebException(404, "Not found");
        }
        return WebResponse.json(call.answer(body));
    }

    private static Call action(Action action) {
        return body -> {
            EditorWorkspace.Reply reply = action.run(WebBody.of(body));
            JsonObject json = new JsonObject();
            json.addProperty("ok", reply.ok());
            json.addProperty("message", reply.message());
            return json;
        };
    }

    private JsonObject state() throws WebException {
        JsonObject json = new JsonObject();
        json.addProperty("revision", workspace.revision());
        json.add("live", live());
        return json;
    }

    private JsonElement live() throws WebException {
        Optional<EditorWorkspace.Live> live = workspace.live();
        if (live.isEmpty()) {
            return JsonNull.INSTANCE;
        }
        JsonObject json = new JsonObject();
        json.addProperty("connected", live.get().connected());
        json.addProperty("player", live.get().player());
        return json;
    }

    private synchronized JsonObject workspace(String sinceOrNull) throws WebException {
        WebContent.Loaded now = content.now();
        JsonObject json = new JsonObject();
        json.addProperty("mode", workspace.mode());
        json.addProperty("title", workspace.title());
        json.addProperty("id", Fingerprints.of(workspace.id()));
        json.addProperty("history", workspace.history().orElse(null));
        json.addProperty("revision", now.revision());
        json.add("live", live());
        json.add("packs", WebJson.packs(now.frame().packs()));
        listing.addTo(json, now, sinceOrNull);
        json.add("speakers", WebJson.speakers(now.frame().assetPacks()));
        json.add("catalog", WebJson.catalog(now.assets()));
        json.add("problems", WebJson.problems(now.snapshot()));
        return json;
    }

    private synchronized JsonObject check(WebBody body) throws WebException {
        List<WebChange> changes = WebChange.all(body);
        JsonObject json = new JsonObject();
        json.add("problems", WebJson.problems(content.with(content.now(), changes)));
        return json;
    }

    private synchronized JsonObject save(WebBody body) throws WebException {
        return save.run(WebChange.all(body), body.flag("force"));
    }

    private synchronized JsonObject pack(WebBody body) throws WebException {
        String name = body.text("name");
        if (!name.matches("[a-z0-9_-]{1,40}")) {
            throw new WebException(400, "Use a to z, 0 to 9, _ and - for the name of a pack");
        }
        JsonObject json = new JsonObject();
        json.add("pack", WebJson.pack(workspace.createPack(name)));
        content.forget();
        return json;
    }
}
