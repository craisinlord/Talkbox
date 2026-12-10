package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextCue;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.text.StyledText;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PowerfulContent {
    private static final String ACTIONS = "actions";
    private static final String NODES = "nodes";
    private static final String TYPE = "type";
    private static final String PARAMETER = "{param.";
    private static final String SEQUENCE = "talkbox:sequence";
    private static final Set<String> SAFE_ACTIONS = Set.of("talkbox:gesture", "talkbox:emote", "talkbox:play_sound", "talkbox:toast", "talkbox:wait",
            "talkbox:end", SEQUENCE);
    private static final Set<String> SAFE_NODES = Set.of("lines", "choice", "branch", "action", "call", "hand_in", "input", "gift", "jump", "end");
    private static final Set<String> CONDITIONS = Set.of("if", "when", "validate");
    private static final List<String> TARGETS = List.of("@sequence:", "@trade:", "@dialogue:");
    private static final Pattern ACTION_TAG = Pattern.compile("\\[[\\s\\p{Z}\\p{Cc}\\p{Cf}/]*action(?![a-z0-9_-])",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE | Pattern.UNICODE_CHARACTER_CLASS);

    private final Map<String, Integer> found = new TreeMap<>();

    private PowerfulContent() {}

    public static boolean changed(Map<ContentKey, JsonObject> before, Map<ContentKey, JsonObject> after) {
        Set<ContentKey> keys = new TreeSet<>(before.keySet());
        keys.addAll(after.keySet());
        for (ContentKey key : keys) {
            JsonObject old = before.get(key);
            JsonObject now = after.get(key);
            if (Objects.equals(old, now)) {
                continue;
            }
            if (old == null || now == null) {
                if (isPowerful(key, old == null ? now : old)) {
                    return true;
                }
            } else if (!key.category().equals(ContentCategories.DIALOGUE) || !DisplayDiff.isDisplayOnly(old, now)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPowerful(ContentKey key, JsonObject json) {
        return json != null && !of(key, json).isEmpty();
    }

    static Map<String, Integer> of(ContentKey key, JsonObject json) {
        if (key.category().startsWith("asset:")) {
            return Map.of();
        }
        PowerfulContent content = new PowerfulContent();
        if (key.category().equals(ContentCategories.DIALOGUE)) {
            content.dialogue(json);
        } else {
            content.add("file " + json);
        }
        return content.found;
    }

    static boolean isPowerfulDialogue(JsonObject json) {
        PowerfulContent content = new PowerfulContent();
        content.dialogue(json);
        return !content.found.isEmpty();
    }

    static List<String> signature(String text, JsonElement named) {
        if (text.indexOf('[') < 0) {
            return List.of();
        }
        int tags = 0;
        Matcher matcher = ACTION_TAG.matcher(text);
        while (matcher.find()) {
            tags++;
        }
        List<StyledText.Event> cues;
        try {
            cues = MarkupParser.lenient().parse(text).text().events().stream().filter(event -> TextCue.isCue(event.tag())).toList();
        } catch (RuntimeException e) {
            return List.of("text " + text);
        }
        List<String> all = new ArrayList<>();
        boolean powerful = false;
        int actions = 0;
        for (StyledText.Event cue : cues) {
            boolean action = cue.tag().equals(TextCue.ACTION_TAG);
            actions += action ? 1 : 0;
            powerful |= action && isPowerful(cue, named);
            all.add(cue.tag() + " " + cue.value() + " " + new TreeMap<>(cue.attributes()));
        }
        if (actions != tags) {
            all.add("text " + text);
            powerful = true;
        }
        return powerful ? all : List.of();
    }

    static List<String> parametersInTags(String text) {
        List<String> found = new ArrayList<>();
        for (int open = text.indexOf('['); open >= 0; open = text.indexOf('[', open + 1)) {
            if (text.indexOf(PARAMETER, open) >= 0) {
                int newline = text.indexOf('\n', open);
                String rest = text.substring(open, newline < 0 ? text.length() : newline);
                int close = closing(rest);
                String tag = rest.substring(0, close);
                if (tag.contains(PARAMETER)) {
                    found.add(tag);
                }
            }
        }
        return found;
    }

    private static int closing(String rest) {
        boolean quoted = false;
        for (int i = 1; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (quoted && c == '\\') {
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (c == ']' && !quoted) {
                return i + 1;
            }
        }
        return rest.length();
    }

    private static boolean isPowerful(StyledText.Event cue, JsonElement named) {
        String name = cue.value() == null ? "" : cue.value().trim();
        JsonElement entry = named != null && named.isJsonObject() ? named.getAsJsonObject().get(name) : null;
        if (entry != null) {
            PowerfulContent inside = new PowerfulContent();
            inside.actions(entry);
            return !inside.found.isEmpty();
        }
        String id = id(name);
        return !SAFE_ACTIONS.contains(id) || id.equals(SEQUENCE) || cue.attributes().containsKey(TYPE);
    }

    private void dialogue(JsonObject json) {
        JsonElement named = json.get(ACTIONS);
        json.entrySet().forEach(entry -> {
            if (entry.getKey().equals(ACTIONS)) {
                if (named.isJsonObject()) {
                    named.getAsJsonObject().entrySet().forEach(action -> actions(action.getValue()));
                } else {
                    actions(named);
                }
            } else if (entry.getKey().equals(NODES) && entry.getValue().isJsonObject()) {
                entry.getValue().getAsJsonObject().entrySet().forEach(node -> node(node.getValue(), named));
            } else {
                walk(entry.getKey(), entry.getValue(), named);
            }
        });
    }

    private void node(JsonElement node, JsonElement named) {
        if (!node.isJsonObject()) {
            walk("", node, named);
            return;
        }
        JsonElement type = node.getAsJsonObject().get(TYPE);
        String name = type == null || type.isJsonNull() ? "lines" : string(type);
        if (!SAFE_NODES.contains(name)) {
            add("node " + node);
        } else if (name.equals("call")) {
            add("call " + node.getAsJsonObject().get("dialogue") + " " + node.getAsJsonObject().get("node"));
        }
        fields(node.getAsJsonObject(), named, true);
    }

    private void fields(JsonObject object, JsonElement named, boolean node) {
        object.entrySet().forEach(entry -> {
            if (!(node && entry.getKey().equals(TYPE))) {
                walk(entry.getKey(), entry.getValue(), named);
            }
        });
    }

    private void walk(String field, JsonElement json, JsonElement named) {
        if (json == null || json.isJsonNull() || CONDITIONS.contains(field)) {
            return;
        }
        if (field.equals(ACTIONS)) {
            actions(json);
        } else if (json.isJsonObject()) {
            if (json.getAsJsonObject().has(TYPE)) {
                add("type " + json);
            }
            fields(json.getAsJsonObject(), named, false);
        } else if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(item -> walk("", item, named));
        } else if (json.getAsJsonPrimitive().isString()) {
            text(json.getAsString(), named);
        }
    }

    private void text(String text, JsonElement named) {
        String target = text.strip();
        if (TARGETS.stream().anyMatch(target::startsWith)) {
            add("target " + target);
        }
        signature(text, named).forEach(this::add);
    }

    private void actions(JsonElement json) {
        if (json == null || json.isJsonNull()) {
            return;
        }
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(this::actions);
            return;
        }
        if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            String id = id(string(object.get(TYPE)));
            if (!SAFE_ACTIONS.contains(id)) {
                add("action " + object);
            } else if (id.equals(SEQUENCE)) {
                object.entrySet().forEach(entry -> {
                    if (!entry.getKey().equals(TYPE)) {
                        actions(entry.getValue());
                    }
                });
            }
            return;
        }
        if (!SAFE_ACTIONS.contains(id(string(json)))) {
            add("action " + json);
        }
    }

    private void add(String signature) {
        found.merge(signature, 1, Integer::sum);
    }

    private static String string(JsonElement json) {
        return json != null && json.isJsonPrimitive() ? json.getAsString() : "";
    }

    private static String id(String text) {
        TbId id = TbId.tryParse(text.trim(), TbId.DEFAULT_NAMESPACE);
        return id == null ? "" : id.toString();
    }
}
