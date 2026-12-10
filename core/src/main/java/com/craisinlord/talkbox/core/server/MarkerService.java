package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.core.net.message.MarkerUpdate;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import com.craisinlord.talkbox.core.runtime.EntrySelector;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;

final class MarkerService {
    static final String QUEST_MARKERS = "questMarkers";
    private static final long MARKER_SEED = 0x7a1cb0L;

    private final TalkboxServer server;

    MarkerService(TalkboxServer server) {
        this.server = server;
    }

    Map<NpcHandle, MarkerKind> compute(OnlinePlayer player, Iterable<NpcHandle> handles) {
        Map<NpcHandle, MarkerKind> result = new LinkedHashMap<>();
        for (NpcHandle handle : handles) {
            result.put(handle, kindFor(player, handle));
        }
        return result;
    }

    MarkerKind kindFor(OnlinePlayer player, NpcHandle handle) {
        Optional<NpcDefinition> found = server.content().content().npc(handle.npc());
        if (found.isEmpty()) {
            return MarkerKind.NONE;
        }
        NpcDefinition npc = found.get();
        try {
            ActionContext ctx = server.context(player.id(), npc.id(), handle, new HashMap<>(), new SplittableRandom(MARKER_SEED));
            NpcPresentation presentation = NpcPresentation.of(npc, ctx);
            if (!presentation.visible() || !presentation.showsMarker()) {
                return MarkerKind.NONE;
            }
            if (server.config().features().isEnabled(QUEST_MARKERS)) {
                PlayerQuests quests = player.quests();
                for (QuestDefinition quest : server.content().questsGivenBy(npc.id())) {
                    if (!quest.hiddenUntilStarted() && quests.availability(quest.id()).canStart()) {
                        return MarkerKind.QUEST_AVAILABLE;
                    }
                }
                for (QuestDefinition quest : server.content().questsTurnedInAt(npc.id())) {
                    if (quests.state(quest.id()) == QuestState.COMPLETED) {
                        return MarkerKind.TURN_IN;
                    }
                }
            }
            if (presentation.dialogue() == null) {
                return MarkerKind.NONE;
            }
            Optional<DialogueDefinition> dialogue = server.content().content().dialogue(presentation.dialogue());
            if (dialogue.isPresent() && server.config().features().isEnabled(QUEST_MARKERS)) {
                MarkerKind entryMarker = entryMarker(dialogue.get(), ctx);
                if (entryMarker != MarkerKind.NONE) {
                    return entryMarker;
                }
            }
            if (dialogue.isEmpty() || dialogue.get().entries().stream().noneMatch(entry -> isNew(player, dialogue.get(), entry))) {
                return MarkerKind.NONE;
            }
            Optional<Entry> winner = EntrySelector.choose(dialogue.get(), ctx);
            if (winner.isPresent() && isNew(player, dialogue.get(), winner.get())) {
                return MarkerKind.NEW_DIALOGUE;
            }
            return MarkerKind.NONE;
        } catch (RuntimeException e) {
            server.platform().log().debug("Talkbox marker check for " + npc.id() + " failed: " + e);
            return MarkerKind.NONE;
        }
    }

    private static MarkerKind entryMarker(DialogueDefinition dialogue, ActionContext ctx) {
        MarkerKind found = MarkerKind.NONE;
        for (Entry entry : dialogue.entries()) {
            if (entry.marker() == Entry.Marker.NONE || !entry.condition().test(ctx)) {
                continue;
            }
            if (entry.marker() == Entry.Marker.QUEST) {
                return MarkerKind.QUEST_AVAILABLE;
            }
            found = MarkerKind.TURN_IN;
        }
        return found;
    }

    private static boolean isNew(OnlinePlayer player, DialogueDefinition dialogue, Entry entry) {
        return entry.priority() > 0 && !entry.fallback() && player.memory().lastSeen(EntrySelector.entryRef(dialogue, entry)).isEmpty();
    }

    void update(OnlinePlayer player) {
        player.markersComputed();
        send(player, player.nearby().values());
    }

    void update(OnlinePlayer player, Collection<NpcHandle> added) {
        if (!added.isEmpty() || player.hasDroppedMarkers()) {
            send(player, added);
        }
    }

    private void send(OnlinePlayer player, Collection<NpcHandle> handles) {
        if (!server.isReady(player.id())) {
            return;
        }
        List<MarkerUpdate.Entry> changes = new ArrayList<>();
        for (NpcHandle handle : player.takeDroppedMarkers()) {
            changes.add(entryFor(handle, MarkerKind.NONE));
        }
        for (NpcHandle handle : new ArrayList<>(handles)) {
            String key = OnlinePlayer.key(handle);
            MarkerKind kind = kindFor(player, handle);
            MarkerKind previous = player.sentMarkers().getOrDefault(key, MarkerKind.NONE);
            if (kind != previous) {
                player.sentMarkers().put(key, kind);
                changes.add(entryFor(handle, kind));
            }
        }
        for (int from = 0; from < changes.size(); from += NetLimits.MAX_MARKERS) {
            List<MarkerUpdate.Entry> batch = changes.subList(from, Math.min(changes.size(), from + NetLimits.MAX_MARKERS));
            server.outbound().send(player.id(), new MarkerUpdate(new ArrayList<>(batch)));
        }
    }

    static MarkerUpdate.Entry entryFor(NpcHandle handle, MarkerKind kind) {
        if (handle.kind() == NpcHandle.Kind.ENTITY && handle.networkId() >= 0) {
            return MarkerUpdate.Entry.entity(handle.networkId(), kind);
        }
        if (handle.kind() == NpcHandle.Kind.BLOCK) {
            return MarkerUpdate.Entry.block(handle.handle(), kind);
        }
        return MarkerUpdate.Entry.npc(handle.npc(), kind);
    }
}
