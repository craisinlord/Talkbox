package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.logic.Action;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DialogueParser {
    private final LogicReader logic;

    public DialogueParser(LogicReader logic) {
        this.logic = logic;
    }

    public DialogueDefinition parse(JsonElement json, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, ContentFields.SCHEMA, FormatChain.FIELD, "speaker", "theme", "resumable", "resume", "cast", "camera",
                "end_on_damage", "actions", "entries", "nodes");
        if (fields.has("resume") && !fields.optBool("resumable", false)) {
            fields.at("resume").warn("\"resume\" has no effect without \"resumable\": true");
        }
        CueParser cues = new CueParser(logic, fields.has("actions") ? namedActions(fields.get("actions"), fields.at("actions")) : Map.of());
        DialogueDefinition dialogue = new DialogueDefinition(
                ctx.file(),
                fields.optInt(FormatChain.FIELD, FormatChain.FIRST_FORMAT),
                fields.optId("speaker"),
                fields.has("entries") ? entries(fields.get("entries"), fields.at("entries")) : List.of(),
                fields.has("nodes") ? nodes(new NodeParser(logic, cues), fields.get("nodes"), fields.at("nodes")) : Map.of(),
                fields.optBool("resumable", false),
                fields.optId("theme"),
                fields.has("resume") ? new ResumeParser(logic, cues).parse(fields.get("resume"), fields.at("resume")) : ResumeSettings.DEFAULT,
                fields.has("cast") ? cast(fields.get("cast"), fields.at("cast")) : List.of(),
                camera(fields),
                fields.has("end_on_damage") ? Boolean.valueOf(fields.optBool("end_on_damage", false)) : null);
        if (fields.has("nodes")) {
            UnnamedLines.warn(dialogue, fields.get("nodes").getAsJsonObject(), fields.at("nodes"));
        }
        fields.finish();
        return dialogue;
    }

    private static TbId camera(ContentFields fields) throws ContentException {
        String value = fields.optString("camera");
        return value == null ? null : JsonFields.parseId(value, TbId.DEFAULT_NAMESPACE, fields.at("camera"));
    }

    private Map<String, List<Action>> namedActions(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonObject()) {
            throw ctx.fail("\"actions\" must be an object mapping names to actions");
        }
        Map<String, List<Action>> named = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            ParseContext actionCtx = ctx.at(entry.getKey());
            named.put(Keys.requireValid(entry.getKey(), "action name", actionCtx), List.copyOf(logic.actions(entry.getValue(), actionCtx)));
        }
        return named;
    }

    private List<TbId> cast(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonArray()) {
            throw ctx.fail("\"cast\" must be a list of NPC ids");
        }
        Set<TbId> cast = new LinkedHashSet<>();
        JsonArray array = json.getAsJsonArray();
        for (int i = 0; i < array.size(); i++) {
            JsonElement element = array.get(i);
            TbId id = element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                    ? TbId.tryParse(element.getAsString(), ctx.defaultNamespace()) : null;
            if (id == null) {
                throw ctx.at(i).fail("Expected an NPC id");
            }
            if (!cast.add(id)) {
                ctx.at(i).warn("'" + id + "' is already in the cast");
            }
        }
        if (cast.size() > DialogueDefinition.MAX_CAST) {
            throw ctx.fail("Too many cast members: " + cast.size() + " (limit " + DialogueDefinition.MAX_CAST + ")");
        }
        return List.copyOf(cast);
    }

    private List<Entry> entries(JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonArray()) {
            throw ctx.fail("\"entries\" must be a list");
        }
        JsonArray array = json.getAsJsonArray();
        List<Entry> entries = new ArrayList<>(array.size());
        List<String> keys = StableKeys.assign(array, StableKeys::entry);
        for (int i = 0; i < array.size(); i++) {
            entries.add(entry(array.get(i), keys.get(i), ctx.at(i)));
        }
        return entries;
    }

    private Entry entry(JsonElement json, String unnamedKey, ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, "id", "when", "priority", "weight", "goto", "marker");
        int weight = fields.optInt("weight", 1);
        if (weight < 0) {
            throw fields.at("weight").fail("Weight must be 0 or more");
        }
        boolean fallback = !fields.has("when");
        Entry.Marker marker = marker(fields);
        Entry entry = new Entry(
                Keys.keyOr(fields, StableKeys.FIELD, unnamedKey),
                fields.condition("when", logic),
                fallback,
                fields.optInt("priority", 0),
                weight,
                fields.requireTarget("goto"),
                marker);
        fields.finish();
        return entry;
    }

    private static Entry.Marker marker(ContentFields fields) throws ContentException {
        String value = fields.optString("marker");
        if (value == null) {
            return Entry.Marker.NONE;
        }
        return switch (value) {
            case "quest" -> Entry.Marker.QUEST;
            case "turn_in" -> Entry.Marker.TURN_IN;
            case "none" -> Entry.Marker.NONE;
            default -> throw fields.at("marker").fail("Unknown marker '" + value + "' (expected quest, turn_in or none)");
        };
    }

    private static Map<String, Node> nodes(NodeParser nodes, JsonElement json, ParseContext ctx) throws ContentException {
        if (!json.isJsonObject()) {
            throw ctx.fail("\"nodes\" must be an object mapping node names to nodes");
        }
        Map<String, Node> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            ParseContext nodeCtx = ctx.at(entry.getKey());
            String id = Keys.requireValid(entry.getKey(), "node name", nodeCtx);
            result.put(id, nodes.parse(id, entry.getValue(), nodeCtx));
        }
        return result;
    }
}
