package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.ContentLookup;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.template.TemplateSet;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class ContentSet implements ContentLookup {
    public static final ContentSet EMPTY = new ContentSet(Map.of(), Map.of(), Map.of(), new ContentProblems(), TemplateSet.EMPTY);

    private final Map<String, Map<TbId, Object>> values;
    private final Map<ContentKey, String> sources;
    private final Map<ContentKey, String> fingerprints;
    private final ContentProblems problems;
    private final ContentIndex index;
    private final Map<TbId, NpcDefinition> npcs;
    private final Map<TbId, DialogueDefinition> dialogues;
    private final TemplateSet templates;
    private final Map<Function<ContentSet, ?>, Object> derived = new ConcurrentHashMap<>();

    ContentSet(Map<String, Map<TbId, Object>> values, Map<ContentKey, String> sources, Map<ContentKey, String> fingerprints,
            ContentProblems problems, TemplateSet templates) {
        Map<String, Map<TbId, Object>> copy = new TreeMap<>();
        values.forEach((category, byId) -> copy.put(category, Collections.unmodifiableMap(new TreeMap<>(byId))));
        this.values = Collections.unmodifiableMap(copy);
        this.sources = Collections.unmodifiableMap(new TreeMap<>(sources));
        this.fingerprints = Map.copyOf(fingerprints);
        this.problems = problems;
        this.npcs = all(NpcLoader.INSTANCE);
        this.dialogues = all(DialogueLoader.INSTANCE);
        this.templates = templates.retain(dialogues.keySet());
        this.index = ContentIndex.build(npcs.values(), dialogues.values());
    }

    @Override
    public Optional<DialogueDefinition> dialogue(TbId id) {
        return Optional.ofNullable(dialogues.get(id));
    }

    @Override
    public Optional<NpcDefinition> npc(TbId id) {
        return Optional.ofNullable(npcs.get(id));
    }

    @Override
    public Collection<DialogueDefinition> dialogues() {
        return dialogues.values();
    }

    @Override
    public Collection<NpcDefinition> npcs() {
        return npcs.values();
    }

    public Optional<Node> node(TbId dialogue, String node) {
        return dialogue(dialogue).flatMap(definition -> definition.node(node));
    }

    public <T> Map<TbId, T> all(CategoryLoader<T> loader) {
        Map<TbId, Object> byId = values.getOrDefault(loader.category(), Map.of());
        Map<TbId, T> typed = new LinkedHashMap<>();
        byId.forEach((id, value) -> {
            if (loader.type().isInstance(value)) {
                typed.put(id, loader.type().cast(value));
            }
        });
        return Collections.unmodifiableMap(typed);
    }

    public <T> Optional<T> get(CategoryLoader<T> loader, TbId id) {
        Object value = values.getOrDefault(loader.category(), Map.of()).get(id);
        return loader.type().isInstance(value) ? Optional.of(loader.type().cast(value)) : Optional.empty();
    }

    public Optional<Object> value(ContentKey key) {
        return Optional.ofNullable(values.getOrDefault(key.category(), Map.of()).get(key.id()));
    }

    public Set<String> categories() {
        return values.keySet();
    }

    public Set<TbId> ids(String category) {
        return values.getOrDefault(category, Map.of()).keySet();
    }

    public boolean contains(String category, TbId id) {
        return ids(category).contains(id);
    }

    public boolean contains(ContentKey key) {
        return contains(key.category(), key.id());
    }

    public Optional<String> sourceOf(ContentKey key) {
        return Optional.ofNullable(sources.get(key));
    }

    public Optional<String> fingerprint(ContentKey key) {
        return Optional.ofNullable(fingerprints.get(key));
    }

    public Set<ContentKey> keys() {
        Set<ContentKey> keys = new TreeSet<>();
        values.forEach((category, byId) -> byId.keySet().forEach(id -> keys.add(new ContentKey(category, id))));
        return keys;
    }

    public int size() {
        return values.values().stream().mapToInt(Map::size).sum();
    }

    public TemplateSet templates() {
        return templates;
    }

    public ContentIndex index() {
        return index;
    }

    public ContentProblems problems() {
        return problems;
    }

    @SuppressWarnings("unchecked")
    public <T> T derived(Function<ContentSet, T> compute) {
        Object found = derived.get(compute);
        if (found == null) {
            found = compute.apply(this);
            Object raced = derived.putIfAbsent(compute, found);
            if (raced != null) {
                found = raced;
            }
        }
        return (T) found;
    }
}
