package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.DialogueLoader;
import com.craisinlord.talkbox.core.load.Failures;
import com.craisinlord.talkbox.core.load.format.FormatChain;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class TemplateExpander {
    public static final String TEMPLATE = "template";
    public static final String ID = "id";
    public static final String DIALOGUE = "dialogue";
    public static final String VARIANTS = "variants";
    private static final Set<String> FILE_META = Set.of(JsonFields.SCHEMA, FormatChain.FIELD, TemplateParser.EXTENDS, TemplateParser.PARAMS);
    private static final Set<String> INLINE_META = Set.of(TEMPLATE, TemplateParser.PARAMS, ID);

    public record Generated(JsonObject json, ContentKey owner) {}

    public record Result(Map<ContentKey, JsonObject> replaced, Map<TbId, Generated> generated, Set<ContentKey> failed, TemplateSet templates) {}

    private record Instance(JsonObject json, TemplateInstance info) {}

    private record Spec(TbId id, ContentKey owner, ParseContext ctx, String field, JsonElement template, JsonElement params, JsonObject overrides) {}

    private record Slot(JsonObject holder, String variant, ParseContext ctx) {}

    private final ContentProblems problems;
    private final Map<TbId, JsonObject> dialogueFiles;
    private final Map<TbId, TemplateDefinition> definitions = new TreeMap<>();
    private final Set<TbId> broken = new TreeSet<>();
    private final TemplateResolver resolver;
    private final Map<ContentKey, JsonObject> replaced = new TreeMap<>();
    private final Map<TbId, Generated> generated = new TreeMap<>();
    private final Map<TbId, TemplateInstance> instances = new TreeMap<>();
    private final Set<TbId> attempted = new TreeSet<>();
    private final Set<ContentKey> failed = new TreeSet<>();

    private TemplateExpander(Map<TbId, JsonObject> dialogueFiles, ContentProblems problems) {
        this.dialogueFiles = dialogueFiles;
        this.problems = problems;
        this.resolver = new TemplateResolver(definitions, broken, problems.of(ContentCategories.TEMPLATE));
    }

    public static Result expand(Map<TbId, JsonObject> templates, Map<TbId, JsonObject> dialogues, Map<TbId, JsonObject> npcs,
            ContentProblems problems) {
        TemplateExpander expander = new TemplateExpander(dialogues, problems);
        expander.run(templates, npcs);
        Map<TbId, TemplateDefinition> usable = new TreeMap<>(expander.definitions);
        usable.keySet().removeIf(id -> expander.failed.contains(ContentKey.template(id)));
        return new Result(expander.replaced, expander.generated, expander.failed, new TemplateSet(usable, expander.instances));
    }

    public static Map<ContentKey, String> expandRaw(Map<ContentKey, String> raw) {
        Map<String, Map<TbId, JsonObject>> files = new TreeMap<>();
        raw.forEach((key, text) -> {
            if (ContentCategories.BUILT_IN.contains(key.category())) {
                object(text).ifPresent(json -> files.computeIfAbsent(key.category(), category -> new TreeMap<>()).put(key.id(), json));
            }
        });
        Result result = expand(files.getOrDefault(ContentCategories.TEMPLATE, Map.of()), files.getOrDefault(ContentCategories.DIALOGUE, Map.of()),
                files.getOrDefault(ContentCategories.NPC, Map.of()), new ContentProblems());
        Map<ContentKey, String> out = new TreeMap<>(raw);
        result.templates().definitions().keySet().forEach(id -> out.remove(ContentKey.template(id)));
        result.replaced().forEach((key, json) -> out.put(key, json.toString()));
        result.generated().forEach((id, dialogue) -> out.put(ContentKey.dialogue(id), dialogue.json().toString()));
        return out;
    }

    private static Optional<JsonObject> object(String text) {
        try {
            JsonElement json = JsonParser.parseString(text);
            return json.isJsonObject() ? Optional.of(json.getAsJsonObject()) : Optional.empty();
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private void run(Map<TbId, JsonObject> templates, Map<TbId, JsonObject> npcs) {
        templates.forEach(this::define);
        for (TbId id : definitions.keySet()) {
            if (resolver.resolve(id).isEmpty()) {
                failed.add(ContentKey.template(id));
            }
        }
        dialogueFiles.forEach((id, json) -> {
            if (json.has(TemplateParser.EXTENDS)) {
                expandFile(id, json);
            }
        });
        npcs.forEach(this::expandNpc);
        for (TbId id : definitions.keySet()) {
            if (!resolver.isExtended(id) && !attempted.contains(id)) {
                problems.of(ContentCategories.TEMPLATE).info(id, "", "Template is never used: nothing extends it and no NPC instantiates it");
            }
        }
    }

    private void define(TbId id, JsonObject json) {
        try {
            definitions.put(id, TemplateParser.parse(id, json, problems.of(ContentCategories.TEMPLATE)));
            return;
        } catch (ContentException e) {
            report(e, ContentKey.template(id));
        } catch (RuntimeException e) {
            problems.of(ContentCategories.TEMPLATE).error(id, "", "Unexpected error while loading the template: " + Failures.unexpected(e));
        }
        broken.add(id);
        failed.add(ContentKey.template(id));
    }

    private void expandFile(TbId id, JsonObject raw) {
        ContentKey key = ContentKey.dialogue(id);
        ParseContext ctx = new ParseContext(id, "", problems.of(ContentCategories.DIALOGUE));
        try {
            JsonObject json = DialogueLoader.INSTANCE.formats().upgrade(raw, ctx);
            Optional<Instance> instance = instantiate(new Spec(id, key, ctx, TemplateParser.EXTENDS, json.get(TemplateParser.EXTENDS),
                    json.get(TemplateParser.PARAMS), without(json, FILE_META)));
            if (instance.isPresent()) {
                replaced.put(key, instance.get().json());
                instances.put(id, instance.get().info());
                return;
            }
        } catch (ContentException e) {
            report(e, key);
        }
        failed.add(key);
    }

    private void expandNpc(TbId npc, JsonObject raw) {
        if (slots(raw, new ParseContext(npc, "", problems.of(ContentCategories.NPC))).isEmpty()) {
            return;
        }
        JsonObject json = raw.deepCopy();
        JsonElement format = json.get(FormatChain.FIELD);
        List<Slot> slots = slots(json, new ParseContext(npc, "", problems.of(ContentCategories.NPC)));
        ContentKey key = ContentKey.npc(npc);
        Map<TbId, Instance> made = new LinkedHashMap<>();
        boolean ok = true;
        for (Slot slot : slots) {
            Optional<Instance> instance = inline(npc, slot, made.keySet(), format);
            if (instance.isPresent()) {
                TbId id = instance.get().info().dialogue();
                made.put(id, instance.get());
                slot.holder().add(DIALOGUE, new JsonPrimitive(id.toString()));
            } else {
                ok = false;
            }
        }
        if (!ok) {
            failed.add(key);
            return;
        }
        replaced.put(key, json);
        made.forEach((id, instance) -> {
            generated.put(id, new Generated(instance.json(), key));
            instances.put(id, instance.info());
        });
    }

    private static List<Slot> slots(JsonObject npc, ParseContext ctx) {
        List<Slot> slots = new ArrayList<>();
        if (isInline(npc)) {
            slots.add(new Slot(npc, null, ctx.at(DIALOGUE)));
        }
        if (npc.has(VARIANTS) && npc.get(VARIANTS).isJsonArray()) {
            JsonArray variants = npc.getAsJsonArray(VARIANTS);
            for (int i = 0; i < variants.size(); i++) {
                if (variants.get(i).isJsonObject() && isInline(variants.get(i).getAsJsonObject())) {
                    JsonObject variant = variants.get(i).getAsJsonObject();
                    String key = JsonFields.isString(variant.get(ID)) ? variant.get(ID).getAsString() : Integer.toString(i);
                    slots.add(new Slot(variant, key, ctx.at(VARIANTS).at(i).at(DIALOGUE)));
                }
            }
        }
        return slots;
    }

    private Optional<Instance> inline(TbId npc, Slot slot, Set<TbId> made, JsonElement format) {
        JsonObject spec = slot.holder().getAsJsonObject(DIALOGUE);
        ParseContext ctx = slot.ctx();
        try {
            TbId template = JsonFields.requireId(spec, TEMPLATE, ctx.defaultNamespace(), ctx);
            TbId id = JsonFields.optId(spec, ID, ctx.defaultNamespace(), ctx);
            if (id == null) {
                id = npc.withPath(path(npc, slot.variant(), template, ctx));
            }
            if (dialogueFiles.containsKey(id) || generated.containsKey(id) || made.contains(id)) {
                throw ctx.fail("The dialogue id " + id + " of this template instance is already taken; set \"id\" to choose another one");
            }
            return instantiate(new Spec(id, ContentKey.npc(npc), ctx, TEMPLATE, spec.get(TEMPLATE), spec.get(TemplateParser.PARAMS),
                    upgradeInline(without(spec, INLINE_META), format, DialogueLoader.INSTANCE.formats(), ctx)));
        } catch (ContentException e) {
            report(e, ContentKey.npc(npc));
            return Optional.empty();
        }
    }

    static JsonObject upgradeInline(JsonObject overrides, JsonElement npcFormat, FormatChain formats, ParseContext ctx) throws ContentException {
        int written = JsonFields.isNumber(npcFormat) ? npcFormat.getAsInt() : FormatChain.FIRST_FORMAT;
        if (written < FormatChain.FIRST_FORMAT || written >= formats.currentFormat()) {
            return overrides;
        }
        JsonObject dated = overrides.deepCopy();
        dated.addProperty(FormatChain.FIELD, written);
        JsonObject upgraded = formats.upgrade(dated, ctx).deepCopy();
        upgraded.remove(FormatChain.FIELD);
        return upgraded;
    }

    private static String path(TbId npc, String variant, TbId template, ParseContext ctx) throws ContentException {
        String path = npc.path() + (variant == null ? "" : "/" + variant) + "/" + template.path();
        if (!TbId.isValidPath(path)) {
            throw ctx.fail("Cannot make a dialogue id out of '" + path + "'; set \"id\"");
        }
        return path;
    }

    private Optional<Instance> instantiate(Spec spec) throws ContentException {
        ParseContext ctx = spec.ctx();
        ParseContext at = ctx.at(spec.field());
        if (!JsonFields.isString(spec.template())) {
            throw at.fail("\"" + spec.field() + "\" must be a template id");
        }
        TbId id = JsonFields.parseId(spec.template().getAsString(), at);
        attempted.add(id);
        if (!resolver.known(id)) {
            throw at.fail("Unknown template " + id + resolver.suggest(id));
        }
        Optional<TemplateResolver.Resolved> resolved = resolver.resolve(id);
        if (resolved.isEmpty()) {
            throw at.fail("Template " + id + " has errors, so it cannot be used");
        }
        Map<String, TemplateParam> params = resolved.get().params();
        Optional<Map<String, JsonElement>> values = values(id, params, spec.params(), ctx.at(TemplateParser.PARAMS));
        boolean known = checkOverrides(id, params, spec.overrides(), ctx);
        if (values.isEmpty() || !known) {
            return Optional.empty();
        }
        JsonObject merged = TemplateResolver.merge(resolved.get().body(), spec.overrides());
        List<ParamSubstitution.Problem> issues = new ArrayList<>();
        JsonObject json = ParamSubstitution.substitute(merged, values.get(), issues).getAsJsonObject();
        issues.forEach(issue -> ctx.error("Template " + id + " at " + issue.location() + ": " + issue.message()));
        if (!issues.isEmpty()) {
            return Optional.empty();
        }
        json.addProperty(FormatChain.FIELD, DialogueLoader.INSTANCE.formats().currentFormat());
        Map<String, ParamType> types = new LinkedHashMap<>();
        params.forEach((name, param) -> types.put(name, param.type()));
        return Optional.of(new Instance(json, new TemplateInstance(spec.id(), id, spec.owner(), ctx.location(), values.get(), types)));
    }

    private static Optional<Map<String, JsonElement>> values(TbId template, Map<String, TemplateParam> params, JsonElement given, ParseContext ctx)
            throws ContentException {
        JsonObject json = JsonFields.objectOrEmpty(given, ctx);
        boolean ok = true;
        for (String name : json.keySet()) {
            if (!params.containsKey(name)) {
                ctx.at(name).error("Unknown parameter '" + name + "' for template " + template
                        + TemplateResolver.suggestParam(name, params.keySet()));
                ok = false;
            }
        }
        Map<String, JsonElement> values = new LinkedHashMap<>();
        for (TemplateParam param : params.values()) {
            JsonElement value = JsonFields.has(json, param.name()) ? json.get(param.name()) : null;
            if (value == null && param.required()) {
                ctx.error("Missing required parameter '" + param.name() + "' (" + param.type().serializedName() + ") for template " + template);
                ok = false;
            } else if (value == null) {
                values.put(param.name(), param.defaultValue());
            } else if (!param.type().accepts(value)) {
                ctx.at(param.name()).error("Parameter '" + param.name() + "' must be " + param.type().expected());
                ok = false;
            } else if (!ParamSubstitution.references(value).isEmpty()) {
                ctx.at(param.name()).error("A parameter value cannot use other parameters");
                ok = false;
            } else {
                values.put(param.name(), param.type().qualify(value, ctx.defaultNamespace()));
            }
        }
        return ok ? Optional.of(values) : Optional.empty();
    }

    private static boolean checkOverrides(TbId template, Map<String, TemplateParam> params, JsonObject overrides, ParseContext ctx) {
        boolean ok = true;
        for (ParamSubstitution.Reference reference : ParamSubstitution.references(overrides)) {
            if (!params.containsKey(reference.name())) {
                ctx.at(reference.location()).error("Template " + template + " has no parameter '" + reference.name() + "'"
                        + TemplateResolver.suggestParam(reference.name(), params.keySet()));
                ok = false;
            }
        }
        for (String location : ParamSubstitution.keysWithReferences(overrides)) {
            ctx.at(location).error("Parameters are not replaced in field or node names");
            ok = false;
        }
        return ok;
    }

    private static boolean isInline(JsonObject holder) {
        return holder.has(DIALOGUE) && holder.get(DIALOGUE).isJsonObject();
    }

    private static JsonObject without(JsonObject json, Set<String> keys) {
        JsonObject out = new JsonObject();
        json.entrySet().forEach(entry -> {
            if (!keys.contains(entry.getKey())) {
                out.add(entry.getKey(), entry.getValue());
            }
        });
        return out;
    }

    private void report(ContentException e, ContentKey file) {
        problems.of(file.category()).error(file.id(), Failures.location(e, file.id()), Failures.message(e));
    }
}
