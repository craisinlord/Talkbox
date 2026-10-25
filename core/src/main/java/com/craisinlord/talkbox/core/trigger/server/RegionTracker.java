package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class RegionTracker {
    private final Map<UUID, State> players = new HashMap<>();

    private static final class State {
        private Set<String> inside = new LinkedHashSet<>();
        private TbId dimension;
        private boolean seeded;
    }

    public List<Occurrence> onMove(UUID player, TbId dimension, double x, double y, double z, TriggerIndex index) {
        State state = players.computeIfAbsent(player, key -> new State());
        Set<String> now = index.regionsAt(dimension, x, y, z);
        List<Occurrence> events = new ArrayList<>();
        TbId previous = state.dimension;
        boolean changedDimension = previous != null && dimension != null && !previous.equals(dimension);
        if (!state.seeded) {
            if (changedDimension) {
                events.add(new Occurrence.DimensionChanged(previous, dimension));
            }
            state.inside = now;
            state.dimension = dimension;
            state.seeded = true;
            return events;
        }
        if (changedDimension) {
            for (String region : state.inside) {
                events.add(new Occurrence.RegionEdge(region, false));
            }
            events.add(new Occurrence.DimensionChanged(previous, dimension));
            for (String region : now) {
                events.add(new Occurrence.RegionEdge(region, true));
            }
        } else {
            for (String region : state.inside) {
                if (!now.contains(region)) {
                    events.add(new Occurrence.RegionEdge(region, false));
                }
            }
            for (String region : now) {
                if (!state.inside.contains(region)) {
                    events.add(new Occurrence.RegionEdge(region, true));
                }
            }
        }
        state.inside = now;
        if (dimension != null) {
            state.dimension = dimension;
        }
        return events;
    }

    public Set<String> inside(UUID player) {
        State state = players.get(player);
        return state == null ? Set.of() : Collections.unmodifiableSet(state.inside);
    }

    public Optional<TbId> dimension(UUID player) {
        State state = players.get(player);
        return state == null ? Optional.empty() : Optional.ofNullable(state.dimension);
    }

    public boolean isSeeded(UUID player) {
        State state = players.get(player);
        return state != null && state.seeded;
    }

    public void reseed() {
        for (State state : players.values()) {
            state.seeded = false;
            state.inside = new LinkedHashSet<>();
        }
    }

    public void forget(UUID player) {
        players.remove(player);
    }

    public void clear() {
        players.clear();
    }
}
