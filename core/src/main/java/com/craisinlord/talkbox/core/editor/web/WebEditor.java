package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.load.Fingerprints;
import com.craisinlord.talkbox.core.authoring.AuthoringPack;
import com.craisinlord.talkbox.core.authoring.ExportScope;
import com.craisinlord.talkbox.core.authoring.PackStats;
import com.craisinlord.talkbox.core.authoring.PackAssets;
import com.craisinlord.talkbox.core.authoring.LangKeys;
import com.craisinlord.talkbox.core.authoring.ModelFiles;
import com.craisinlord.talkbox.core.authoring.RawRefs;
import com.craisinlord.talkbox.core.authoring.StatsReport;
import com.google.gson.JsonArray;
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
    private final WebMedia media;
    private final Map<String, Call> calls;

    WebEditor(EditorWorkspace workspace) {
        this.workspace = Objects.requireNonNull(workspace, "workspace");
        this.content = new WebContent(workspace);
        this.save = new WebSave(workspace, content);
        this.media = new WebMedia(workspace);
        this.calls = Map.ofEntries(
                Map.entry("GET state", body -> state()),
                Map.entry("GET workspace", body -> workspace(null)),
                Map.entry("POST workspace", body -> workspace(WebBody.of(body).textOrNull("since"))),
                Map.entry("POST check", body -> check(WebBody.of(body))),
                Map.entry("POST save", body -> save(WebBody.of(body))),
                Map.entry("POST pack", body -> pack(WebBody.of(body))),
                Map.entry("POST play", action(body -> workspace.play(body.id("dialogue"), body.textOrNull("node")))),
                Map.entry("POST sequence", action(body -> workspace.sequence(body.id("sequence"), body.textOrNull("track"), body.integer("step")))),
                Map.entry("POST summon", action(body -> workspace.summon(body.id("npc")))),
                Map.entry("POST talk", action(body -> workspace.talk(body.id("npc")))),
                Map.entry("POST animate", action(body -> workspace.animate(body.text("kind").equals("gesture"), body.text("name")))),
                Map.entry("GET here", body -> here()),
                Map.entry("GET stats", body -> stats()),
                Map.entry("GET lang", body -> lang()),
                Map.entry("GET media", body -> mediaList()),
                Map.entry("POST media", body -> mediaChange(WebBody.of(body))),
                Map.entry("POST expression", body -> expression(WebBody.of(body))));
    }

    WebResponse answer(String method, String path, byte[] body) throws WebException {
        if (method.equals("GET") && path.startsWith("asset?")) return asset(path.substring("asset?".length()));
        if (method.equals("GET") && path.startsWith("doc/")) {
            String name = path.substring("doc/".length());
            try {
                String text = WebAssets.doc(name).orElseThrow(() -> new WebException(404, "Help page not found"));
                JsonObject json = new JsonObject();
                json.addProperty("name", name);
                json.addProperty("text", text);
                return WebResponse.json(json);
            } catch (java.io.IOException e) {
                throw new WebException(500, "Help page could not be read");
            }
        }
        Call call = calls.get(method + ' ' + path);
        if (call == null) {
            throw new WebException(404, "Not found");
        }
        return WebResponse.json(call.answer(body));
    }

    private WebResponse asset(String query) throws WebException {
        String pack = null;
        String name = null;
        try {
            for (String part : query.split("&")) {
                String[] pair = part.split("=", 2);
                if (pair.length != 2) throw new WebException(400, "Use a pack and file path");
                String key = java.net.URLDecoder.decode(pair[0], java.nio.charset.StandardCharsets.UTF_8);
                String value = java.net.URLDecoder.decode(pair[1], java.nio.charset.StandardCharsets.UTF_8);
                if (key.equals("pack") && pack == null) pack = value;
                else if (key.equals("path") && name == null) name = value;
                else throw new WebException(400, "Use a pack and file path");
            }
        } catch (IllegalArgumentException e) {
            throw new WebException(400, "Use a pack and file path");
        }
        boolean sound = name != null && name.matches("[a-z0-9_.-]+/sounds/[a-z0-9_./-]+\\.ogg");
        if (pack == null || name == null || !sound && !name.matches("[a-z0-9_.-]+/(talkbox|textures)/[a-z0-9_./-]+\\.png")
                || java.util.Arrays.stream(name.split("/")).anyMatch(part -> part.equals(".") || part.equals("..") || part.startsWith("."))) {
            throw new WebException(400, "That is not a picture or sound path this page can read");
        }
        WebContent.Loaded now = content.last();
        java.nio.file.Path file = null;
        for (java.nio.file.Path root : now.frame().assetPacks()) {
            if (!WebListing.assetSource(now.frame(), root).equals(pack)) continue;
            java.nio.file.Path candidate = root.resolve("assets").resolve(name).normalize();
            if (!candidate.startsWith(root.resolve("assets").normalize())) continue;
            java.nio.file.Path cursor = root.toAbsolutePath().normalize();
            boolean link = false;
            for (java.nio.file.Path part : root.toAbsolutePath().normalize().relativize(candidate.toAbsolutePath().normalize())) {
                cursor = cursor.resolve(part);
                if (isLink(cursor)) link = true;
            }
            if (!link && java.nio.file.Files.isRegularFile(candidate, java.nio.file.LinkOption.NOFOLLOW_LINKS)) file = candidate;
            break;
        }
        if (file == null) throw new WebException(404, sound ? "Sound not found" : "PNG not found");
        try {
            if (java.nio.file.Files.size(file) > (sound ? WebMedia.MAX_SOUND_BYTES : WebMedia.MAX_PICTURE_BYTES)) {
                throw new WebException(413, sound ? "That sound is too large to play here" : "That PNG is too large to preview");
            }
            byte[] bytes = java.nio.file.Files.readAllBytes(file);
            return sound ? WebResponse.ogg(bytes) : WebResponse.png(bytes);
        } catch (java.io.IOException e) {
            throw new WebException(404, sound ? "Sound not found" : "PNG not found");
        }
    }

    private static boolean isLink(java.nio.file.Path path) {
        try {
            java.nio.file.attribute.BasicFileAttributes found = java.nio.file.Files.readAttributes(path,
                    java.nio.file.attribute.BasicFileAttributes.class, java.nio.file.LinkOption.NOFOLLOW_LINKS);
            return found.isSymbolicLink() || found.isOther();
        } catch (java.io.IOException e) {
            return false;
        }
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

    private JsonObject here() throws WebException {
        EditorWorkspace.Spot spot = workspace.here();
        JsonObject json = new JsonObject();
        json.add("pos", numbers(spot.x(), spot.y(), spot.z()));
        json.addProperty("dimension", spot.dimension());
        if (spot.block() != null) {
            json.add("block", numbers(spot.block()[0], spot.block()[1], spot.block()[2]));
        }
        return json;
    }

    private static JsonArray numbers(double... values) {
        JsonArray array = new JsonArray();
        for (double value : values) {
            array.add(Math.round(value * 10) / 10.0);
        }
        return array;
    }

    private JsonObject state() throws WebException {
        JsonObject json = new JsonObject();
        json.addProperty("revision", workspace.revision());
        json.add("live", live());
        return json;
    }

    private JsonObject stats() throws WebException {
        WebContent.Loaded now = content.now();
        Map<com.craisinlord.talkbox.core.load.ContentKey, String> raw = AuthoringPack.rawJson(now.snapshot().sources());
        AuthoringPack pack = AuthoringPack.withAssets(now.snapshot().content(), raw, now.assets());
        Map<com.craisinlord.talkbox.core.api.TbId, ModelFiles.Model> models = new java.util.TreeMap<>();
        PackAssets packAssets = PackAssets.empty();
        for (java.nio.file.Path assetPack : now.frame().assetPacks()) {
            models.putAll(ModelFiles.inPack(assetPack));
            packAssets.addPack(assetPack);
        }
        pack = pack.withModelFiles(models).withLangAssets(packAssets);
        StatsReport report = PackStats.compute(pack, ExportScope.all());
        JsonObject json = new JsonObject();
        JsonObject totals = new JsonObject();
        totals.addProperty("dialogues", report.totals().dialogues());
        totals.addProperty("nodes", report.totals().nodes());
        totals.addProperty("lines", report.totals().lines());
        totals.addProperty("choices", report.totals().choices());
        totals.addProperty("words", report.totals().words());
        totals.addProperty("barkLines", report.totals().barkLines());
        totals.addProperty("questTexts", report.totals().questTexts());
        json.add("totals", totals);
        JsonArray groups = new JsonArray();
        for (String name : StatsReport.SECTION_ORDER) {
            List<String> items = report.findings(name);
            if (items.isEmpty()) continue;
            JsonObject group = new JsonObject();
            group.addProperty("name", name);
            JsonArray rows = new JsonArray();
            for (String item : items) rows.add(statItem(item, now));
            group.add("items", rows);
            groups.add(group);
        }
        json.add("groups", groups);
        RawRefs refs = RawRefs.scan(raw);
        JsonArray flags = new JsonArray();
        java.util.Set<String> names = new java.util.TreeSet<>();
        names.addAll(refs.sets().keySet());
        names.addAll(refs.reads().keySet());
        for (String name : names) {
            JsonObject flag = new JsonObject();
            flag.addProperty("name", name);
            flag.add("sets", uses(refs.sets().getOrDefault(name, List.of())));
            flag.add("reads", uses(refs.reads().getOrDefault(name, List.of())));
            flags.add(flag);
        }
        json.add("flags", flags);
        json.addProperty("findingCount", report.findingCount());
        return json;
    }

    private JsonObject lang() throws WebException {
        WebContent.Loaded now = content.now();
        Map<com.craisinlord.talkbox.core.load.ContentKey, String> raw = AuthoringPack.rawJson(now.snapshot().sources());
        LangKeys keys = LangKeys.scan(raw);
        PackAssets assets = PackAssets.empty();
        for (java.nio.file.Path assetPack : now.frame().assetPacks()) assets.addPack(assetPack);
        JsonObject json = new JsonObject();
        JsonArray locales = new JsonArray();
        assets.languages().keySet().forEach(locales::add);
        json.add("locales", locales);
        JsonArray rows = new JsonArray();
        keys.uses().forEach((key, uses) -> {
            JsonObject row = new JsonObject();
            row.addProperty("key", key);
            keys.fallback(key).ifPresent(value -> row.addProperty("fallback", value));
            JsonArray locations = new JsonArray();
            for (LangKeys.Use use : uses) {
                JsonObject location = new JsonObject();
                location.addProperty("category", use.file().category());
                location.addProperty("id", use.file().id().toString());
                location.addProperty("location", use.location());
                locations.add(location);
            }
            row.add("uses", locations);
            rows.add(row);
        });
        json.add("rows", rows);
        return json;
    }

    private static JsonArray uses(List<RawRefs.Use> uses) {
        JsonArray array = new JsonArray();
        for (RawRefs.Use use : uses) {
            JsonObject row = new JsonObject();
            row.addProperty("category", use.file().category());
            row.addProperty("id", use.file().id().toString());
            row.addProperty("location", use.location());
            array.add(row);
        }
        return array;
    }

    private static JsonObject statItem(String item, WebContent.Loaded now) {
        JsonObject row = new JsonObject();
        row.addProperty("text", item);
        com.craisinlord.talkbox.core.load.ContentKey found = null;
        for (com.craisinlord.talkbox.core.load.ContentKey key : now.snapshot().trees().keySet()) {
            if (item.contains(key.id().toString()) && (found == null || key.id().toString().length() > found.id().toString().length())) found = key;
        }
        if (found != null) {
            row.addProperty("category", found.category());
            row.addProperty("id", found.id().toString());
            int hash = item.indexOf(found.id().toString() + '#');
            if (hash >= 0) {
                int start = hash + found.id().toString().length() + 1;
                int end = start;
                while (end < item.length() && (Character.isLetterOrDigit(item.charAt(end)) || "_.-".indexOf(item.charAt(end)) >= 0)) end++;
                if (end > start) row.addProperty("node", item.substring(start, end));
            }
        }
        return row;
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

    private synchronized JsonObject mediaList() throws WebException {
        return media.list(content.now());
    }

    private synchronized JsonObject mediaChange(WebBody body) throws WebException {
        JsonObject json = media.change(content.now(), body);
        content.forget();
        return json;
    }

    private static JsonObject expression(WebBody body) throws WebException {
        String text = body.text("text");
        JsonObject json = new JsonObject();
        if (text.length() > 4000) throw new WebException(400, "That expression is too long");
        try {
            com.craisinlord.talkbox.core.logic.expr.Expression expression = com.craisinlord.talkbox.core.logic.expr.Expression.compile(text.strip());
            json.addProperty("ok", true);
            JsonArray reads = new JsonArray();
            expression.variables().forEach(ref -> reads.add(ref.toString()));
            json.add("reads", reads);
            JsonArray calls = new JsonArray();
            expression.functions().forEach(calls::add);
            json.add("calls", calls);
            json.addProperty("constant", expression.isConstant());
        } catch (com.craisinlord.talkbox.core.logic.expr.ExpressionSyntaxException e) {
            json.addProperty("ok", false);
            json.addProperty("error", e.reason());
            json.addProperty("column", e.column() + text.length() - text.stripLeading().length());
        }
        return json;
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
