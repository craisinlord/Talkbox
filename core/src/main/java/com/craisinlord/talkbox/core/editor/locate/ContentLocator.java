package com.craisinlord.talkbox.core.editor.locate;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.editor.json.JsonEdit;
import com.craisinlord.talkbox.core.editor.json.JsonEditException;
import com.craisinlord.talkbox.core.editor.json.JsonPath;
import com.craisinlord.talkbox.core.editor.json.JsonSpans;
import com.craisinlord.talkbox.core.editor.json.JsonSplicer;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.DialogueLoader;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.craisinlord.talkbox.core.load.parse.StableKeys;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.template.NamespaceFill;
import com.craisinlord.talkbox.core.load.template.TemplateExpander;
import com.craisinlord.talkbox.core.load.template.TemplateInstance;
import com.craisinlord.talkbox.core.load.template.TemplateParser;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ContentLocator {
    private static final String NODES = "nodes";
    private static final Pattern INLINE = Pattern.compile("(?:variants\\[(\\d+)]\\.)?dialogue");

    private record Layer(ContentKey file, String source, JsonPath base, JsonObject json, boolean template) {
        Optional<JsonElement> node(String node) {
            JsonElement nodes = json.get(NODES);
            return nodes != null && nodes.isJsonObject() ? Optional.ofNullable(nodes.getAsJsonObject().get(node)) : Optional.empty();
        }

        JsonPath nodePath(String node) {
            return base.key(NODES).key(node);
        }
    }

    private record Parsed(String source, JsonSpans.Span root, JsonElement json) {}

    private final ContentSnapshot snapshot;
    private final Map<ContentKey, Parsed> parsed = new ConcurrentHashMap<>();
    private final Map<TbId, List<Layer>> layers = new ConcurrentHashMap<>();

    public ContentLocator(ContentSnapshot snapshot) {
        this.snapshot = snapshot;
    }

    public ContentSnapshot snapshot() {
        return snapshot;
    }

    public Located locate(TextSlot slot) {
        try {
            return find(slot);
        } catch (JsonEditException e) {
            return Located.failed(slot, e.getMessage());
        } catch (RuntimeException e) {
            return Located.failed(slot, "The text could not be found in its file");
        }
    }

    private Located find(TextSlot slot) throws JsonEditException {
        List<Layer> layers = layers(slot.dialogue());
        Layer layer = owner(layers, slot.node());
        JsonElement raw = layer.node(slot.node()).orElseThrow();
        JsonElement expanded = expandedNode(slot.dialogue(), slot.node());
        int index = 0;
        if (slot.kind().inList()) {
            List<String> keys = keys(expanded, slot.kind());
            index = keys.indexOf(slot.key());
            if (index < 0 || keys.lastIndexOf(slot.key()) != index) {
                throw new JsonEditException(index < 0 ? "'" + slot.key() + "' is not in node '" + slot.node() + "' any more"
                        : "Node '" + slot.node() + "' has '" + slot.key() + "' twice");
            }
            if (TextPosition.list(raw, slot.kind()).map(JsonArray::size).orElse(-1) != keys.size()) {
                throw new JsonEditException("The text is not where it was expected");
            }
        }
        JsonPath nodePath = layer.nodePath(slot.node());
        TextPosition position = TextPosition.find(nodePath, raw, slot.kind(), index);
        Optional<String> parameter = position.parameterName();
        List<Place> places = new ArrayList<>();
        Layer instance = layers.get(0);
        if (parameter.isPresent()) {
            parameter(slot, instance, parameter.get(), position.named()).ifPresent(places::add);
        } else {
            places.add(direct(slot, layer, position, index));
        }
        if (layer.template()) {
            override(slot, instance, layer, raw, index).ifPresent(places::add);
        }
        for (Place place : places) {
            check(place);
        }
        return new Located(slot, position.translateKey().orElse(""), places, "");
    }

    private Place direct(TextSlot slot, Layer layer, TextPosition position, int index) throws JsonEditException {
        String id = position.named() || position.translateKey().isPresent() || !keyed(slot) ? null : slot.key();
        Place.Memory memory = id == null ? Place.Memory.KEPT : Place.Memory.ID_WRITTEN;
        int uses = 1;
        if (layer.template()) {
            List<TbId> users = users(layer, slot.node());
            uses = users.size();
            for (TbId user : users) {
                if (id != null && !keys(expandedNode(user, slot.node()), slot.kind()).get(index).equals(id)) {
                    memory = Place.Memory.KEPT_HERE;
                }
            }
        }
        return new Place(layer.template() ? Place.Kind.TEMPLATE : Place.Kind.FILE, layer.file(), layer.source(), position.text(), null, uses, memory,
                text -> position.edits(text, id));
    }

    private Optional<Place> parameter(TextSlot slot, Layer instance, String name, boolean named) throws JsonEditException {
        JsonPath base = instance.base();
        JsonElement params = instance.json().get(TemplateParser.PARAMS);
        JsonElement value = params != null && params.isJsonObject() ? params.getAsJsonObject().get(name) : null;
        Place.Memory memory = named || !keyed(slot) ? Place.Memory.KEPT : Place.Memory.LOST;
        if (value != null && !value.isJsonNull()) {
            TextPosition position = TextPosition.parameter(base.key(TemplateParser.PARAMS).key(name), value);
            return Optional.of(new Place(Place.Kind.PARAMETER, instance.file(), instance.source(), position.text(), name, 1,
                    position.translateKey().isPresent() ? Place.Memory.KEPT : memory, text -> position.edits(text, null)));
        }
        JsonElement used = snapshot.content().templates().instance(slot.dialogue()).map(found -> found.values().get(name)).orElse(null);
        if (used == null || !used.isJsonPrimitive() || !used.getAsJsonPrimitive().isString()) {
            return Optional.empty();
        }
        return Optional.of(new Place(Place.Kind.PARAMETER, instance.file(), instance.source(), used.getAsString(), name, 1, memory,
                text -> List.of(added(instance, params, name, value != null, text))));
    }

    private static JsonEdit added(Layer instance, JsonElement params, String name, boolean isNull, String text) {
        JsonPath path = instance.base().key(TemplateParser.PARAMS);
        if (isNull) {
            return new JsonEdit.Set(path.key(name), new JsonPrimitive(text));
        }
        if (params != null && params.isJsonObject()) {
            return new JsonEdit.Insert(path, params.getAsJsonObject().size(), name, new JsonPrimitive(text));
        }
        JsonObject made = new JsonObject();
        made.addProperty(name, text);
        return params != null ? new JsonEdit.Set(path, made)
                : new JsonEdit.Insert(instance.base(), instance.json().size(), TemplateParser.PARAMS, made);
    }

    private Optional<Place> override(TextSlot slot, Layer instance, Layer layer, JsonElement raw, int index) throws JsonEditException {
        JsonElement copy = NamespaceFill.fill(raw, layer.file().id().namespace());
        TextPosition inCopy = TextPosition.find(JsonPath.ROOT, copy, slot.kind(), index);
        String id = inCopy.named() || inCopy.translateKey().isPresent() || !keyed(slot) ? null : slot.key();
        JsonElement nodes = instance.json().get(NODES);
        if (nodes != null && !nodes.isJsonObject()) {
            return Optional.empty();
        }
        String shown = inCopy.parameterName().isPresent() ? expandedText(slot, index) : inCopy.text();
        return Optional.of(new Place(Place.Kind.OVERRIDE, instance.file(), instance.source(), shown, null, 1,
                id == null ? Place.Memory.KEPT : Place.Memory.ID_WRITTEN, text -> {
            JsonElement changed = JsonParser.parseString(JsonSplicer.apply(copy.toString(), inCopy.edits(text, id)).text());
            if (nodes == null) {
                JsonObject made = new JsonObject();
                made.add(slot.node(), changed);
                return List.of(new JsonEdit.Insert(instance.base(), instance.json().size(), NODES, made));
            }
            return List.of(new JsonEdit.Insert(instance.base().key(NODES), nodes.getAsJsonObject().size(), slot.node(), changed));
        }));
    }

    private String expandedText(TextSlot slot, int index) throws JsonEditException {
        return TextPosition.find(JsonPath.ROOT, expandedNode(slot.dialogue(), slot.node()), slot.kind(), index).text();
    }

    private void check(Place place) throws JsonEditException {
        JsonSpans.Span root = parsed(place.file()).root();
        for (JsonEdit edit : place.edits().to(place.text())) {
            JsonSpans.resolve(root, edit.path());
        }
    }

    private static boolean keyed(TextSlot slot) {
        return slot.kind() == TextSlot.Kind.LINE || slot.kind() == TextSlot.Kind.CHOICE;
    }

    private static List<String> keys(JsonElement node, TextSlot.Kind kind) throws JsonEditException {
        return StableKeys.assign(TextPosition.list(node, kind).orElseThrow(() -> new JsonEditException("The text is not where it was expected")),
                StableKeys::text);
    }

    private JsonElement expandedNode(TbId dialogue, String node) throws JsonEditException {
        JsonObject tree = snapshot.trees().get(ContentKey.dialogue(dialogue));
        JsonElement nodes = tree == null ? null : tree.get(NODES);
        JsonElement found = nodes != null && nodes.isJsonObject() ? nodes.getAsJsonObject().get(node) : null;
        if (found == null) {
            throw new JsonEditException("Node '" + node + "' of " + dialogue + " is not in a file");
        }
        return found;
    }

    private List<TbId> users(Layer layer, String node) throws JsonEditException {
        List<TbId> users = new ArrayList<>();
        for (TemplateInstance instance : snapshot.content().templates().instances().values()) {
            List<Layer> layers = layers(instance.dialogue());
            if (layers.stream().anyMatch(other -> other.file().equals(layer.file())) && owner(layers, node).file().equals(layer.file())) {
                users.add(instance.dialogue());
            }
        }
        return users;
    }

    private static Layer owner(List<Layer> layers, String node) throws JsonEditException {
        for (Layer layer : layers) {
            Optional<JsonElement> found = layer.node(node);
            if (found.isPresent() && !found.get().isJsonNull()) {
                return layer;
            }
            if (found.isPresent()) {
                break;
            }
        }
        throw new JsonEditException("Node '" + node + "' is not in a file");
    }

    private List<Layer> layers(TbId dialogue) throws JsonEditException {
        List<Layer> known = layers.get(dialogue);
        if (known == null) {
            known = List.copyOf(readLayers(dialogue));
            layers.put(dialogue, known);
        }
        return known;
    }

    private List<Layer> readLayers(TbId dialogue) throws JsonEditException {
        List<Layer> layers = new ArrayList<>();
        Optional<TemplateInstance> found = snapshot.content().templates().instance(dialogue);
        if (found.isEmpty()) {
            layers.add(layer(ContentKey.dialogue(dialogue), JsonPath.ROOT, false));
            return layers;
        }
        TemplateInstance instance = found.get();
        layers.add(layer(instance.owner(), instance.inline() ? inline(instance.location()) : JsonPath.ROOT, false));
        TbId template = instance.template();
        Set<TbId> seen = new HashSet<>();
        while (template != null && seen.add(template)) {
            Layer layer = layer(ContentKey.template(template), JsonPath.ROOT, true);
            layers.add(layer);
            JsonElement parent = layer.json().get(TemplateParser.EXTENDS);
            template = parent == null || parent.isJsonNull() ? null : TbId.tryParse(parent.getAsString().trim(), template.namespace());
        }
        return layers;
    }

    private static JsonPath inline(String location) throws JsonEditException {
        Matcher matcher = INLINE.matcher(location);
        if (!matcher.matches()) {
            throw new JsonEditException("The dialogue inside the NPC file could not be found");
        }
        JsonPath holder = matcher.group(1) == null ? JsonPath.ROOT
                : JsonPath.of(TemplateExpander.VARIANTS).index(Integer.parseInt(matcher.group(1)));
        return holder.key(TemplateExpander.DIALOGUE);
    }

    private Parsed parsed(ContentKey key) throws JsonEditException {
        Parsed known = parsed.get(key);
        if (known == null) {
            ContentFile file = snapshot.file(key).orElseThrow(() -> new JsonEditException("There is no file for " + key));
            String text = file.read();
            known = new Parsed(file.sourceName(), JsonSpans.parse(text), JsonParser.parseString(text));
            parsed.put(key, known);
        }
        return known;
    }

    private Layer layer(ContentKey key, JsonPath base, boolean template) throws JsonEditException {
        Parsed file = parsed(key);
        JsonSpans.resolve(file.root(), base);
        JsonElement json = file.json();
        if (!json.isJsonObject()) {
            throw new JsonEditException("The file of " + key + " is not an object");
        }
        JsonElement format = json.getAsJsonObject().get(FormatChain.FIELD);
        if (format != null && format.isJsonPrimitive() && format.getAsJsonPrimitive().isNumber()
                && format.getAsInt() < DialogueLoader.INSTANCE.formats().currentFormat()) {
            throw new JsonEditException("The file of " + key + " uses an older format; update it first");
        }
        for (JsonPath.Step step : base.steps()) {
            json = step instanceof JsonPath.Key name ? json.getAsJsonObject().get(name.name())
                    : json.getAsJsonArray().get(((JsonPath.Index) step).index());
        }
        return new Layer(key, file.source(), base, json.getAsJsonObject(), template);
    }
}
