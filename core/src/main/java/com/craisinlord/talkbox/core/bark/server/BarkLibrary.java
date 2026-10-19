package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.load.BarkCategoryLoader;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public record BarkLibrary(Map<TbId, BarkSet> sets, Map<TbId, TbId> npcSets, Map<TbId, TbId> npcSpeakers) {
    public static final BarkLibrary EMPTY = new BarkLibrary(Map.of(), Map.of(), Map.of());

    public BarkLibrary {
        sets = sets == null ? Map.of() : Map.copyOf(sets);
        npcSets = npcSets == null ? Map.of() : Map.copyOf(npcSets);
        npcSpeakers = npcSpeakers == null ? Map.of() : Map.copyOf(npcSpeakers);
    }

    public static BarkLibrary of(ContentSet content) {
        return of(BarkCategoryLoader.all(content).values(), content.npcs());
    }

    public static BarkLibrary of(Collection<BarkSet> sets, Collection<NpcDefinition> npcs) {
        Map<TbId, BarkSet> byId = new HashMap<>();
        for (BarkSet set : sets) {
            byId.put(set.id(), set);
        }
        Map<TbId, TbId> npcSets = new HashMap<>();
        Map<TbId, TbId> speakers = new HashMap<>();
        for (NpcDefinition npc : npcs) {
            if (npc.barks() != null && byId.containsKey(npc.barks())) {
                npcSets.put(npc.id(), npc.barks());
                if (npc.speaker() != null) {
                    speakers.put(npc.id(), npc.speaker());
                }
            }
        }
        return new BarkLibrary(byId, npcSets, speakers);
    }

    public Optional<BarkSet> setFor(TbId npc) {
        TbId set = npc == null ? null : npcSets.get(npc);
        return set == null ? Optional.empty() : Optional.ofNullable(sets.get(set));
    }

    public TbId speakerFor(TbId npc) {
        return npc == null ? null : npcSpeakers.get(npc);
    }

    public boolean isEmpty() {
        return npcSets.isEmpty();
    }
}
