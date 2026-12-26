package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.criterion.CriterionEvent;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class CriteriaBridge implements ServerService {
    static final int MAX_PENDING = 256;

    private final TalkboxServer server;
    private final Map<UUID, Set<CriterionEvent>> pending = new LinkedHashMap<>();

    CriteriaBridge(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "criteria";
    }

    void talkedTo(UUID player, TbId npc, TbId dialogue) {
        if (npc != null) {
            add(player, new CriterionEvent.TalkedTo(npc, dialogue));
        }
    }

    void nodeReached(UUID player, TbId dialogue, String node, TbId npc) {
        add(player, new CriterionEvent.NodeReached(dialogue, node, npc));
    }

    void questCompleted(UUID player, TbId quest) {
        add(player, new CriterionEvent.QuestCompleted(quest));
    }

    void variableChanged(UUID playerOrNull, TbId npc, VariableRef ref, Value now, Collection<UUID> sharing) {
        CriterionEvent event = new CriterionEvent.FlagSet(ref, ref.scope() == VariableScope.NPC ? npc : null, now);
        if (ref.scope() == VariableScope.GLOBAL) {
            for (UUID player : server.platform().onlinePlayers()) {
                add(player, event);
            }
        } else if (ref.scope() == VariableScope.VILLAGE || ref.scope() == VariableScope.TEAM) {
            sharing.forEach(player -> add(player, event));
        } else if (playerOrNull != null) {
            add(playerOrNull, event);
        }
    }

    void flush() {
        if (pending.isEmpty()) {
            return;
        }
        Map<UUID, Set<CriterionEvent>> due = new LinkedHashMap<>(pending);
        pending.clear();
        due.forEach(this::fire);
    }

    void playerLeaving(UUID player) {
        Set<CriterionEvent> due = pending.remove(player);
        if (due != null) {
            fire(player, due);
        }
    }

    @Override
    public void stop() {
        pending.clear();
    }

    private void add(UUID player, CriterionEvent event) {
        Set<CriterionEvent> events = pending.computeIfAbsent(player, key -> new LinkedHashSet<>());
        if (events.size() < MAX_PENDING) {
            events.add(event);
        }
    }

    private void fire(UUID player, Set<CriterionEvent> events) {
        for (CriterionEvent event : new ArrayList<>(events)) {
            try {
                server.platform().fireCriterion(player, event);
            } catch (RuntimeException e) {
                server.platform().log().error("Talkbox could not fire the advancement criterion " + event.type().id() + " for " + player, e);
            }
        }
    }
}
