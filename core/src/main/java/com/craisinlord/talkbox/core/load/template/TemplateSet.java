package com.craisinlord.talkbox.core.load.template;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class TemplateSet {
    public static final TemplateSet EMPTY = new TemplateSet(Map.of(), Map.of());

    private final Map<TbId, TemplateDefinition> definitions;
    private final Map<TbId, TemplateInstance> instances;

    public TemplateSet(Map<TbId, TemplateDefinition> definitions, Map<TbId, TemplateInstance> instances) {
        this.definitions = Collections.unmodifiableMap(new TreeMap<>(definitions));
        this.instances = Collections.unmodifiableMap(new TreeMap<>(instances));
    }

    public Map<TbId, TemplateDefinition> definitions() {
        return definitions;
    }

    public Map<TbId, TemplateInstance> instances() {
        return instances;
    }

    public Optional<TemplateDefinition> definition(TbId id) {
        return Optional.ofNullable(definitions.get(id));
    }

    public Optional<TemplateInstance> instance(TbId dialogue) {
        return Optional.ofNullable(instances.get(dialogue));
    }

    public List<TemplateInstance> instancesOf(TbId template) {
        return instances.values().stream().filter(instance -> instance.template().equals(template)).collect(Collectors.toList());
    }

    public TemplateSet retain(Set<TbId> dialogues) {
        Map<TbId, TemplateInstance> kept = new TreeMap<>(instances);
        kept.keySet().retainAll(dialogues);
        return kept.size() == instances.size() ? this : new TemplateSet(definitions, kept);
    }

    public boolean isEmpty() {
        return definitions.isEmpty() && instances.isEmpty();
    }
}
