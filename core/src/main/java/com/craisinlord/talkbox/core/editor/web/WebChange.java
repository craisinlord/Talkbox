package com.craisinlord.talkbox.core.editor.web;

import com.craisinlord.talkbox.core.editor.server.CandidateSource;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentLoader;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

record WebChange(String source, ContentKey key, String base, String text) {
    static final int MAX = 200;

    static List<WebChange> all(WebBody body) throws WebException {
        JsonArray array = body.list("changes");
        if (array.isEmpty() || array.size() > MAX) {
            throw new WebException(400, "Between 1 and " + MAX + " files can change at once");
        }
        List<WebChange> changes = new ArrayList<>();
        Set<Map.Entry<String, ContentKey>> seen = new HashSet<>();
        for (JsonElement element : array) {
            if (!element.isJsonObject()) {
                throw WebBody.strange();
            }
            WebChange change = of(new WebBody(element.getAsJsonObject()));
            if (!seen.add(Map.entry(change.source(), change.key()))) {
                throw WebBody.strange();
            }
            changes.add(change);
        }
        return changes;
    }

    private static WebChange of(WebBody body) throws WebException {
        return new WebChange(body.text("source"), new ContentKey(body.text("category"), body.id("id")),
                Objects.requireNonNullElse(body.textOrNull("base"), EditorFiles.ABSENT), body.textOrNull("text"));
    }

    static List<ContentSource> in(List<ContentSource> sources, List<WebChange> changes) {
        List<ContentSource> changed = sources;
        for (WebChange change : changes) {
            if (change.key().category().startsWith("asset:")) {
                continue;
            }
            changed = CandidateSource.in(changed, change.source(), change.key(), change.text());
        }
        return changed;
    }

    boolean deletes() {
        return text == null;
    }

    JsonObject json() {
        JsonObject json = new JsonObject();
        json.addProperty("source", source);
        json.addProperty("category", key.category());
        json.addProperty("id", key.id().toString());
        return json;
    }

    WebException refused(String why) {
        return new WebException(409, key.category() + ' ' + key.id() + " cannot be saved: " + why);
    }

    void requireJson() throws WebException {
        try {
            if (deletes() || ContentLoader.parseStrict(text).isJsonObject()) {
                return;
            }
        } catch (IOException | RuntimeException | StackOverflowError e) {
            throw refused("it is not valid JSON");
        }
        throw refused("it must be a JSON object");
    }
}
