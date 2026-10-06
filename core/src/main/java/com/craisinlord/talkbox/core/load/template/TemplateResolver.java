package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

final class TemplateResolver {
    static final String NODES = "nodes";

    record Resolved(Map<String, TemplateParam> params, JsonObject body) {}

    private final Map<TbId, TemplateDefinition> definitions;
    private final Set<TbId> broken;
    private final ContentProblems problems;
    private final Map<TbId, Optional<Resolved>> resolved = new HashMap<>();
    private final Set<TbId> extended = new HashSet<>();

    TemplateResolver(Map<TbId, TemplateDefinition> definitions, Set<TbId> broken, ContentProblems problems) {
        this.definitions = definitions;
        this.broken = broken;
        this.problems = problems;
    }

    boolean known(TbId id) {
        return definitions.containsKey(id) || broken.contains(id);
    }

    boolean isExtended(TbId id) {
        return extended.contains(id);
    }

    Optional<Resolved> resolve(TbId id) {
        return resolve(id, new ArrayList<>());
    }

    String suggest(TbId missing) {
        Set<String> names = new TreeSet<>();
        definitions.keySet().forEach(id -> names.add(id.toString()));
        String closest = Suggestions.closest(missing.toString(), names);
        return closest == null ? "" : " (did you mean " + closest + "?)";
    }

    static String suggestParam(String name, Set<String> known) {
        String closest = Suggestions.closest(name, known);
        return closest == null ? "" : " (did you mean '" + closest + "'?)";
    }

    private Optional<Resolved> resolve(TbId id, List<TbId> chain) {
        Optional<Resolved> done = resolved.get(id);
        if (done != null) {
            return done;
        }
        TemplateDefinition definition = definitions.get(id);
        if (definition == null) {
            return Optional.empty();
        }
        if (chain.contains(id)) {
            reportCycle(chain.subList(chain.indexOf(id), chain.size()));
            return Optional.empty();
        }
        Optional<Resolved> parent = Optional.of(new Resolved(Map.of(), new JsonObject()));
        if (definition.parent() != null) {
            extended.add(definition.parent());
            chain.add(id);
            parent = resolve(definition.parent(), chain);
            chain.remove(chain.size() - 1);
            if (resolved.containsKey(id)) {
                return resolved.get(id);
            }
        }
        Optional<Resolved> result = parent.isPresent() ? build(definition, parent.get()) : badParent(definition);
        resolved.put(id, result);
        return result;
    }

    private void reportCycle(List<TbId> cycle) {
        for (int i = 0; i < cycle.size(); i++) {
            List<String> path = new ArrayList<>();
            for (int j = 0; j <= cycle.size(); j++) {
                path.add(cycle.get((i + j) % cycle.size()).toString());
            }
            problems.error(cycle.get(i), TemplateParser.EXTENDS, "Templates extend each other in a cycle: " + String.join(" -> ", path));
            resolved.put(cycle.get(i), Optional.empty());
        }
    }

    private Optional<Resolved> badParent(TemplateDefinition definition) {
        problems.error(definition.id(), TemplateParser.EXTENDS, known(definition.parent())
                ? "Extends template " + definition.parent() + ", which has errors"
                : "Unknown template " + definition.parent() + suggest(definition.parent()));
        return Optional.empty();
    }

    private Optional<Resolved> build(TemplateDefinition definition, Resolved parent) {
        Map<String, TemplateParam> params = new LinkedHashMap<>(parent.params());
        params.putAll(definition.params());
        JsonObject body = merge(parent.body(), definition.body());
        boolean ok = checkReferences(definition.id(), body, params);
        Set<String> used = new HashSet<>();
        ParamSubstitution.references(body).forEach(reference -> used.add(reference.name()));
        for (String name : definition.params().keySet()) {
            if (!used.contains(name)) {
                problems.warning(definition.id(), TemplateParser.PARAMS + "." + name, "Parameter '" + name + "' is never used");
            }
        }
        return ok ? Optional.of(new Resolved(params, body)) : Optional.empty();
    }

    private boolean checkReferences(TbId id, JsonObject body, Map<String, TemplateParam> params) {
        boolean ok = true;
        for (ParamSubstitution.Reference reference : ParamSubstitution.references(body)) {
            if (!params.containsKey(reference.name())) {
                problems.error(id, reference.location(), "Unknown parameter '" + reference.name() + "'"
                        + suggestParam(reference.name(), params.keySet()) + "; declare it in \"params\"");
                ok = false;
            }
        }
        for (String location : ParamSubstitution.keysWithReferences(body)) {
            problems.error(id, location, "Parameters are not replaced in field or node names");
            ok = false;
        }
        return ok;
    }

    static JsonObject merge(JsonObject base, JsonObject overrides) {
        JsonObject result = base.deepCopy();
        for (Map.Entry<String, JsonElement> entry : overrides.entrySet()) {
            String key = entry.getKey();
            JsonElement value = entry.getValue();
            if (key.equals(NODES) && value.isJsonObject() && result.has(NODES) && result.get(NODES).isJsonObject()) {
                JsonObject nodes = result.getAsJsonObject(NODES);
                value.getAsJsonObject().entrySet().forEach(node -> put(nodes, node.getKey(), node.getValue()));
            } else {
                put(result, key, value);
            }
        }
        return result;
    }

    private static void put(JsonObject target, String key, JsonElement value) {
        if (value.isJsonNull()) {
            target.remove(key);
        } else {
            target.add(key, value.deepCopy());
        }
    }
}
