package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.logic.expr.Expression;
import com.craisinlord.talkbox.core.logic.expr.ExpressionSyntaxException;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RawRefs {
    public record Use(ContentKey file, String location) {}

    private static final Set<String> SET_TYPES = Set.of("talkbox:set_flag", "talkbox:set_variable", "talkbox:add", "talkbox:add_counter",
            "talkbox:remove_variable");
    private static final Set<String> READ_TYPES = Set.of("talkbox:flag", "talkbox:counter", "talkbox:variable");
    private static final Set<String> QUEST_START_TYPES = Set.of("talkbox:start_quest");
    private static final Set<String> CONDITION_KEYS = Set.of("when", "if", "validate", "prerequisites", "fail_when", "fail_if", "name_known",
            "visible_to", "condition", "conditions", "unless");
    private static final Set<String> LOGIC_KEYS = Set.of("all", "any", "not", "items");
    private static final Pattern VAR_TAG = Pattern.compile("\\[var\\s*=\\s*\"?([A-Za-z0-9_.:/\\-]+)");
    private static final Pattern GESTURE_TAG = Pattern.compile("\\[gesture\\s*=\\s*\"?([A-Za-z0-9_.:/\\-]+)");
    private static final Pattern EMOTE_TAG = Pattern.compile("\\[emote\\s*=\\s*\"?([A-Za-z0-9_.:/\\-]+)");
    private static final Set<String> GESTURE_TYPES = Set.of("talkbox:gesture", "talkbox:npc_gesture");
    private static final Set<String> EMOTE_TYPES = Set.of("talkbox:emote", "talkbox:npc_emote");
    private static final Pattern CHOICE_PATH = Pattern.compile("nodes\\.(.+)\\.choices\\[\\d+]");
    private static final Pattern POSITION = Pattern.compile("[^:]+(?::[^:]+)*:\\d+");
    private static final Pattern CHOSE = Pattern.compile("\\bchose\\(\\s*['\"]([^'\"]+)['\"]");
    private static final String SEQUENCE_PREFIX = "@sequence:";
    private static final String DIALOGUE_PREFIX = "@dialogue:";
    private static final String TRADE_PREFIX = "@trade:";

    private final Map<String, List<Use>> sets = new TreeMap<>();
    private final Map<String, List<Use>> reads = new TreeMap<>();
    private final Map<TbId, List<Use>> questStarts = new TreeMap<>();
    private final Map<TbId, List<Use>> sequences = new TreeMap<>();
    private final Map<TbId, List<Use>> barks = new TreeMap<>();
    private final Map<TbId, List<Use>> dialogues = new TreeMap<>();
    private final Map<TbId, List<Use>> trades = new TreeMap<>();
    private final Map<TbId, List<Use>> gestures = new TreeMap<>();
    private final Map<TbId, List<Use>> emotes = new TreeMap<>();
    private final Map<String, List<Use>> choicePositions = new TreeMap<>();
    private final Set<String> numberedChoices = new TreeSet<>();
    private final Set<ContentKey> unreadable = new TreeSet<>();

    private RawRefs() {}

    public static RawRefs scan(Map<ContentKey, String> raw) {
        RawRefs refs = new RawRefs();
        raw.forEach((key, json) -> {
            try {
                refs.walk(JsonParser.parseString(json), "", false, key);
            } catch (RuntimeException e) {
                refs.unreadable.add(key);
            }
        });
        return refs;
    }

    public static RawRefs scanTrees(Map<ContentKey, ? extends JsonElement> trees, LoadMemo memo) {
        RawRefs refs = new RawRefs();
        trees.forEach((key, json) -> refs.add(memo.of(RawRefs.class, key, json, () -> {
            RawRefs one = new RawRefs();
            one.walk(json, "", false, key);
            return one;
        })));
        return refs;
    }

    private void add(RawRefs other) {
        addAll(sets, other.sets);
        addAll(reads, other.reads);
        addAll(questStarts, other.questStarts);
        addAll(sequences, other.sequences);
        addAll(barks, other.barks);
        addAll(dialogues, other.dialogues);
        addAll(trades, other.trades);
        addAll(gestures, other.gestures);
        addAll(emotes, other.emotes);
        addAll(choicePositions, other.choicePositions);
        numberedChoices.addAll(other.numberedChoices);
        unreadable.addAll(other.unreadable);
    }

    private static <K> void addAll(Map<K, List<Use>> into, Map<K, List<Use>> from) {
        from.forEach((key, uses) -> into.computeIfAbsent(key, k -> new ArrayList<>()).addAll(uses));
    }

    public Map<String, List<Use>> sets() {
        return Collections.unmodifiableMap(sets);
    }

    public Map<String, List<Use>> reads() {
        return Collections.unmodifiableMap(reads);
    }

    public Map<TbId, List<Use>> questStarts() {
        return Collections.unmodifiableMap(questStarts);
    }

    public Map<TbId, List<Use>> sequences() {
        return Collections.unmodifiableMap(sequences);
    }

    public Map<TbId, List<Use>> barks() {
        return Collections.unmodifiableMap(barks);
    }

    public Map<TbId, List<Use>> dialogues() {
        return Collections.unmodifiableMap(dialogues);
    }

    public Map<TbId, List<Use>> trades() {
        return Collections.unmodifiableMap(trades);
    }

    public Map<TbId, List<Use>> gestures() {
        return Collections.unmodifiableMap(gestures);
    }

    public Map<TbId, List<Use>> emotes() {
        return Collections.unmodifiableMap(emotes);
    }

    public Map<String, List<Use>> choicePositions() {
        Map<String, List<Use>> result = new TreeMap<>(choicePositions);
        result.keySet().removeAll(numberedChoices);
        return Collections.unmodifiableMap(result);
    }

    public Set<ContentKey> unreadable() {
        return Collections.unmodifiableSet(unreadable);
    }

    public Set<String> readNeverSet() {
        Set<String> result = new TreeSet<>(reads.keySet());
        result.removeAll(sets.keySet());
        return result;
    }

    public Set<String> setNeverRead() {
        Set<String> result = new TreeSet<>(sets.keySet());
        result.removeAll(reads.keySet());
        return result;
    }

    private void walk(JsonElement element, String path, boolean condition, ContentKey file) {
        if (element == null || element.isJsonNull()) {
            return;
        }
        if (element.isJsonObject()) {
            JsonObject object = element.getAsJsonObject();
            String type = type(object);
            numberedChoice(object, path, file);
            if (type != null) {
                if (type.equals("talkbox:choice_taken") && isString(object, "choice")) {
                    choicePosition(object.get("choice").getAsString(), join(path, "choice"), file);
                }
                if (type.equals("talkbox:build") && isString(object, "flag")) {
                    String flag = object.get("flag").getAsString();
                    variable(flag.indexOf('.') < 0 ? VariableScope.VILLAGE.prefix() + "." + flag : flag, join(path, "flag"), file, sets);
                }
                if (SET_TYPES.contains(type)) {
                    variableField(object, path, file, sets);
                } else if (READ_TYPES.contains(type)) {
                    variableField(object, path, file, reads);
                } else if (type.equals("talkbox:expression") && isString(object, "expression")) {
                    expression(object.get("expression").getAsString(), join(path, "expression"), file);
                } else if (type.equals("talkbox:input") && isString(object, "variable") && file.category().equals("dialogue")) {
                    variable(object.get("variable").getAsString(), join(path, "variable"), file, sets);
                } else if (GESTURE_TYPES.contains(type) && isString(object, "gesture")) {
                    animation(object.get("gesture").getAsString(), join(path, "gesture"), file, gestures);
                } else if (EMOTE_TYPES.contains(type) && isString(object, "emote")) {
                    animation(object.get("emote").getAsString(), join(path, "emote"), file, emotes);
                } else if (QUEST_START_TYPES.contains(type) && isString(object, "quest")) {
                    id(object.get("quest").getAsString(), file, join(path, "quest"), questStarts);
                }
            }
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                String key = entry.getKey();
                String child = join(path, key);
                JsonElement value = entry.getValue();
                if (key.equals("barks") && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
                    id(value.getAsString(), file, child, barks);
                }
                boolean childCondition = CONDITION_KEYS.contains(key) || condition && LOGIC_KEYS.contains(key);
                walk(value, child, childCondition, file);
            }
            return;
        }
        if (element.isJsonArray()) {
            for (int i = 0; i < element.getAsJsonArray().size(); i++) {
                walk(element.getAsJsonArray().get(i), path + "[" + i + "]", condition, file);
            }
            return;
        }
        if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
            String text = element.getAsString();
            if (condition) {
                expression(text, path, file);
            }
            tags(VAR_TAG, text, name -> variable(name, path, file, reads));
            tags(GESTURE_TAG, text, name -> animation(name, path, file, gestures));
            tags(EMOTE_TAG, text, name -> animation(name, path, file, emotes));
            target(text.strip(), path, file);
        }
    }

    private static void tags(Pattern pattern, String text, Consumer<String> sink) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            String name = matcher.group(1);
            while (name.endsWith("/")) {
                name = name.substring(0, name.length() - 1);
            }
            sink.accept(name);
        }
    }

    private static void animation(String name, String path, ContentKey file, Map<TbId, List<Use>> into) {
        String key = name.strip().toLowerCase(Locale.ROOT);
        TbId id = key.indexOf(':') > 0 ? TbId.tryParse(key, TbId.DEFAULT_NAMESPACE) : null;
        if (id != null && !id.namespace().equals(TbId.DEFAULT_NAMESPACE)) {
            add(into, id, file, path);
        }
    }

    private void target(String text, String path, ContentKey file) {
        if (text.startsWith(SEQUENCE_PREFIX)) {
            id(text.substring(SEQUENCE_PREFIX.length()), file, path, sequences);
        } else if (text.startsWith(TRADE_PREFIX)) {
            id(text.substring(TRADE_PREFIX.length()), file, path, trades);
        } else if (text.startsWith(DIALOGUE_PREFIX)) {
            String rest = text.substring(DIALOGUE_PREFIX.length());
            int hash = rest.indexOf('#');
            id(hash >= 0 ? rest.substring(0, hash) : rest, file, path, dialogues);
        }
    }

    private void numberedChoice(JsonObject object, String path, ContentKey file) {
        Matcher matcher = CHOICE_PATH.matcher(path);
        if (file.category().equals("dialogue") && matcher.matches() && isString(object, "id") && Keys.isIndexKey(object.get("id").getAsString())) {
            numberedChoices.add(file.id() + "#" + matcher.group(1) + ":" + object.get("id").getAsString());
        }
    }

    private void choicePosition(String text, String path, ContentKey file) {
        String ref = text.strip();
        if (POSITION.matcher(ref).matches()) {
            add(choicePositions, ref.indexOf('#') >= 0 || !file.category().equals("dialogue") ? ref : file.id() + "#" + ref, file, path);
        }
    }

    private void expression(String source, String path, ContentKey file) {
        Matcher chosen = CHOSE.matcher(source);
        while (chosen.find()) {
            choicePosition(chosen.group(1), path, file);
        }
        if (source.indexOf('.') < 0) {
            return;
        }
        try {
            for (VariableRef ref : Expression.compile(source.strip()).variables()) {
                add(reads, ref.toString(), file, path);
            }
        } catch (ExpressionSyntaxException | RuntimeException e) {
            return;
        }
    }

    private void variableField(JsonObject object, String path, ContentKey file, Map<String, List<Use>> into) {
        String key = isString(object, "flag") ? "flag" : isString(object, "variable") ? "variable" : null;
        if (key != null) {
            variable(object.get(key).getAsString(), join(path, key), file, into);
        }
    }

    private void variable(String text, String path, ContentKey file, Map<String, List<Use>> into) {
        try {
            add(into, VariableRef.parse(text.strip(), VariableScope.PLAYER).toString(), file, path);
        } catch (IllegalArgumentException e) {
            return;
        }
    }

    private static void id(String text, ContentKey file, String path, Map<TbId, List<Use>> into) {
        TbId id = TbId.tryParse(text.strip(), file.id().namespace());
        if (id != null) {
            into.computeIfAbsent(id, key -> new ArrayList<>()).add(new Use(file, path));
        }
    }

    private static <K> void add(Map<K, List<Use>> into, K key, ContentKey file, String path) {
        into.computeIfAbsent(key, k -> new ArrayList<>()).add(new Use(file, path));
    }

    private static String type(JsonObject object) {
        if (!isString(object, "type")) {
            return null;
        }
        String type = object.get("type").getAsString().strip();
        return type.indexOf(':') >= 0 ? type : TbId.DEFAULT_NAMESPACE + ":" + type;
    }

    private static boolean isString(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
    }

    private static String join(String path, String key) {
        return path.isEmpty() ? key : path + "." + key;
    }
}
