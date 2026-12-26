package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.net.message.QuestWaypointsMessage;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import com.craisinlord.talkbox.core.quest.engine.QuestProgress;
import com.craisinlord.talkbox.core.state.store.PlayerMemory;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;

final class OnlinePlayer {
    private final UUID id;
    private final PlayerState state;
    private final PlayerMemory memory;
    private QuestProgress progress;
    private final Map<String, MarkerKind> sentMarkers = new HashMap<>();
    private List<QuestWaypointsMessage.Waypoint> sentWaypoints;
    private final Map<TbId, AddonWaypoint> addonWaypoints = new LinkedHashMap<>();
    private final Map<String, NpcHandle> nearby = new LinkedHashMap<>();
    private final Map<String, Long> proximityFired = new HashMap<>();
    private final Set<String> proximityInRange = new HashSet<>();
    private PlayerQuests quests;
    private final List<NpcHandle> droppedMarkers = new ArrayList<>();
    private boolean markersDirty = true;
    private final UpdatePacer markerPacer = new UpdatePacer();
    private boolean waypointsDirty;

    OnlinePlayer(UUID id, PlayerState state) {
        this(id, state, UnaryOperator.identity());
    }

    OnlinePlayer(UUID id, PlayerState state, UnaryOperator<String> choiceRefs) {
        this.id = Objects.requireNonNull(id, "id");
        this.state = Objects.requireNonNull(state, "state");
        this.memory = new PlayerMemory(state, choiceRefs);
        loadProgress();
    }

    private void loadProgress() {
        progress = state.sections().get(QuestSection.SECTION);
        progress.onChange(state::markDirty);
    }

    void memoryReset() {
        loadProgress();
        sentWaypoints = null;
        proximityFired.clear();
        proximityInRange.clear();
    }

    UUID id() {
        return id;
    }

    PlayerState state() {
        return state;
    }

    PlayerMemory memory() {
        return memory;
    }

    QuestProgress progress() {
        return progress;
    }

    PlayerQuests quests() {
        if (quests == null) {
            throw new IllegalStateException("Quests are not attached for " + id);
        }
        return quests;
    }

    void attachQuests(PlayerQuests quests) {
        this.quests = Objects.requireNonNull(quests, "quests");
        this.markersDirty = true;
    }

    Map<String, MarkerKind> sentMarkers() {
        return sentMarkers;
    }

    List<QuestWaypointsMessage.Waypoint> sentWaypoints() {
        return sentWaypoints;
    }

    void sentWaypoints(List<QuestWaypointsMessage.Waypoint> value) {
        sentWaypoints = value;
    }

    Map<TbId, AddonWaypoint> addonWaypoints() {
        return addonWaypoints;
    }

    List<NpcHandle> rememberNearby(List<NpcHandle> handles) {
        Map<String, NpcHandle> before = new LinkedHashMap<>(nearby);
        List<NpcHandle> added = new ArrayList<>();
        nearby.clear();
        for (NpcHandle handle : handles) {
            String key = key(handle);
            nearby.put(key, handle);
            NpcHandle known = before.get(key);
            if (known != null && known.networkId() == handle.networkId()) {
                continue;
            }
            added.add(handle);
            if (known != null && sentMarkers.getOrDefault(key, MarkerKind.NONE) != MarkerKind.NONE) {
                droppedMarkers.add(known);
            }
            sentMarkers.remove(key);
        }
        before.forEach((key, handle) -> {
            if (!nearby.containsKey(key) && sentMarkers.getOrDefault(key, MarkerKind.NONE) != MarkerKind.NONE) {
                droppedMarkers.add(handle);
            }
        });
        sentMarkers.keySet().retainAll(nearby.keySet());
        return added;
    }

    boolean hasDroppedMarkers() {
        return !droppedMarkers.isEmpty();
    }

    List<NpcHandle> takeDroppedMarkers() {
        List<NpcHandle> dropped = List.copyOf(droppedMarkers);
        droppedMarkers.clear();
        return dropped;
    }

    Map<String, NpcHandle> nearby() {
        return nearby;
    }

    Map<String, Long> proximityFired() {
        return proximityFired;
    }

    Set<String> proximityInRange() {
        return proximityInRange;
    }

    boolean markersDirty() {
        return markersDirty;
    }

    boolean markersDue(long tick) {
        return markersDirty && markerPacer.take(tick);
    }

    void markWaypointsDirty() {
        waypointsDirty = true;
    }

    boolean takeWaypointsDirty() {
        boolean was = waypointsDirty;
        waypointsDirty = false;
        return was;
    }

    void markMarkersDirty() {
        markersDirty = true;
    }

    void markersComputed() {
        markersDirty = false;
    }

    static String key(NpcHandle handle) {
        return handle.kind().name() + "|" + handle.npc() + "|" + handle.handle();
    }
}
