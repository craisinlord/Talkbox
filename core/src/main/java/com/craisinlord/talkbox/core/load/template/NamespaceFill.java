package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.TbId;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NamespaceFill {
    private static final Set<String> ID_FIELDS = Set.of("speaker", "dialogue", "theme", "npc", "quest", "trade", "sequence", "voice",
            "faction", "function");
    private static final Set<String> ID_LIST_FIELDS = Set.of("cast");
    private static final List<String> TARGET_PREFIXES = List.of("@dialogue:", "@trade:", "@sequence:");

    private NamespaceFill() {}

    public static JsonElement fill(JsonElement json, String namespace) {
        return fill(json, null, namespace);
    }

    private static JsonElement fill(JsonElement json, String key, String namespace) {
        if (json == null || json.isJsonNull()) {
            return json;
        }
        if (json.isJsonObject()) {
            JsonObject copy = new JsonObject();
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                copy.add(entry.getKey(), fill(entry.getValue(), entry.getKey(), namespace));
            }
            return copy;
        }
        if (json.isJsonArray()) {
            JsonArray copy = new JsonArray();
            json.getAsJsonArray().forEach(item -> copy.add(fill(item, key != null && ID_LIST_FIELDS.contains(key) ? "npc" : null, namespace)));
            return copy;
        }
        if (!json.getAsJsonPrimitive().isString()) {
            return json;
        }
        String text = json.getAsString();
        for (String prefix : TARGET_PREFIXES) {
            if (text.startsWith(prefix)) {
                return new JsonPrimitive(prefix + id(text.substring(prefix.length()), namespace));
            }
        }
        return key != null && ID_FIELDS.contains(key) ? new JsonPrimitive(id(text, namespace)) : json;
    }

    static String id(String text, String namespace) {
        int hash = text.indexOf('#');
        String path = hash < 0 ? text : text.substring(0, hash);
        return TbId.isValidPath(path) ? namespace + ":" + text : text;
    }
}
