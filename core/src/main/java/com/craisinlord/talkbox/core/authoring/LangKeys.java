package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class LangKeys {
    static final String TRANSLATE = "translate";
    static final String FALLBACK = "fallback";
    static final String VALUES = "values";
    private static final String COMPONENTS = "components";

    public record Use(ContentKey file, String location, String fallback, List<String> values) {
        public Use {
            values = List.copyOf(values);
        }

        public String where() {
            return file + (location.isEmpty() ? "" : " " + location);
        }
    }

    private final Map<String, List<Use>> uses = new TreeMap<>();
    private final Set<String> strings = new TreeSet<>();

    private LangKeys() {}

    public static LangKeys scan(Map<ContentKey, String> raw) {
        LangKeys keys = new LangKeys();
        raw.forEach((file, json) -> {
            try {
                keys.add(file, JsonParser.parseString(json));
            } catch (RuntimeException e) {
                return;
            }
        });
        return keys;
    }

    public static LangKeys scanTrees(Map<ContentKey, ? extends JsonElement> trees, LoadMemo memo) {
        LangKeys keys = new LangKeys();
        trees.forEach((key, json) -> {
            LangKeys one = memo.of(LangKeys.class, key, json, () -> {
                LangKeys made = new LangKeys();
                made.add(key, json);
                return made;
            });
            keys.strings.addAll(one.strings);
            one.uses.forEach((name, uses) -> keys.uses.computeIfAbsent(name, k -> new ArrayList<>()).addAll(uses));
        });
        return keys;
    }

    public Map<String, List<Use>> uses() {
        return Collections.unmodifiableMap(uses);
    }

    public boolean mentions(String text) {
        return strings.contains(text);
    }

    public Optional<String> fallback(String key) {
        return uses.getOrDefault(key, List.of()).stream().map(Use::fallback).filter(text -> text != null).findFirst();
    }

    public LangKeys within(ExportScope scope) {
        LangKeys result = new LangKeys();
        result.strings.addAll(strings);
        uses.forEach((key, all) -> {
            List<Use> kept = all.stream().filter(use -> includes(scope, use.file())).toList();
            if (!kept.isEmpty()) {
                result.uses.put(key, new ArrayList<>(kept));
            }
        });
        return result;
    }

    private static boolean includes(ExportScope scope, ContentKey file) {
        return file.category().equals(ContentCategories.DIALOGUE) ? scope.includes(file.id()) : scope.includesNonDialogue(file.id());
    }

    private void add(ContentKey file, JsonElement json) {
        if (!file.category().equals(ContentCategories.TEMPLATE)) {
            walk(json, "", file);
        }
    }

    private void walk(JsonElement element, String path, ContentKey file) {
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            String key = string(object, TRANSLATE);
            if (key != null && !key.isBlank()) {
                uses.computeIfAbsent(key, k -> new ArrayList<>()).add(new Use(file, path, string(object, FALLBACK), values(object.get(VALUES))));
            }
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                if (!entry.getKey().equals(COMPONENTS)) {
                    walk(entry.getValue(), path.isEmpty() ? entry.getKey() : path + "." + entry.getKey(), file);
                }
            }
        } else if (element.isJsonArray()) {
            for (int i = 0; i < element.getAsJsonArray().size(); i++) {
                walk(element.getAsJsonArray().get(i), path + "[" + i + "]", file);
            }
        } else if (isString(element)) {
            strings.add(element.getAsString());
        }
    }

    private static List<String> values(JsonElement element) {
        List<String> values = new ArrayList<>();
        if (isString(element)) {
            values.add(element.getAsString());
        } else if (element != null && element.isJsonArray()) {
            element.getAsJsonArray().forEach(value -> {
                if (isString(value)) {
                    values.add(value.getAsString());
                }
            });
        }
        return values;
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return isString(value) ? value.getAsString() : null;
    }

    private static boolean isString(JsonElement element) {
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString();
    }
}
