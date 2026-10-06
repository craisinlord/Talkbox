package com.craisinlord.talkbox.core.npc;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class AutoBinds {
    public static final String NO_AUTO_BIND_TAG = "talkbox.no_auto_bind";
    public static final AutoBinds EMPTY = new AutoBinds(Map.of());

    private final Map<TbId, List<NpcDefinition>> byType;

    private AutoBinds(Map<TbId, List<NpcDefinition>> byType) {
        this.byType = byType;
    }

    public static AutoBinds of(Collection<NpcDefinition> npcs) {
        Map<TbId, List<NpcDefinition>> byType = new HashMap<>();
        for (NpcDefinition npc : npcs) {
            if (npc.autoBind() != null) {
                byType.computeIfAbsent(npc.autoBind().entityType(), key -> new ArrayList<>()).add(npc);
            }
        }
        Comparator<NpcDefinition> order = Comparator.comparingInt((NpcDefinition npc) -> -specificity(npc.autoBind()))
                .thenComparing(npc -> npc.id().toString());
        byType.values().forEach(list -> list.sort(order));
        return new AutoBinds(Collections.unmodifiableMap(byType));
    }

    public boolean isEmpty() {
        return byType.isEmpty();
    }

    public Set<TbId> types() {
        return byType.keySet();
    }

    public Optional<TbId> match(TbId type, Set<String> tags, String name) {
        if (tags.contains(NO_AUTO_BIND_TAG)) {
            return Optional.empty();
        }
        for (NpcDefinition npc : byType.getOrDefault(type, List.of())) {
            NpcDefinition.AutoBind bind = npc.autoBind();
            if ((bind.tag() == null || tags.contains(bind.tag())) && (bind.name() == null || bind.name().equals(name))) {
                return Optional.of(npc.id());
            }
        }
        return Optional.empty();
    }

    private static int specificity(NpcDefinition.AutoBind bind) {
        return (bind.tag() == null ? 0 : 2) + (bind.name() == null ? 0 : 1);
    }
}
