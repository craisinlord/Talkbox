package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.craisinlord.talkbox.core.world.PieceFrame;
import com.craisinlord.talkbox.core.world.PieceLookup;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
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
        private List<PieceGroup> groups = List.of();
        private TbId pieceDimension;
        private List<PieceFrame> pieces = List.of();
    }

    private record PieceGroup(PieceFrame primary, List<PieceFrame> nearby) {}

    public List<Occurrence> onMove(UUID player, TbId dimension, double x, double y, double z, TriggerIndex index) {
        return onMove(player, dimension, x, y, z, index, PieceLookup.NONE);
    }

    public List<Occurrence> onMove(UUID player, TbId dimension, double x, double y, double z, TriggerIndex index, PieceLookup lookup) {
        State state = players.computeIfAbsent(player, key -> new State());
        state.pieces = pieces(state, dimension, x, y, z, index, lookup);
        Set<String> now = index.regionsAt(dimension, x, y, z, state.pieces);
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

    private static List<PieceFrame> pieces(State state, TbId dimension, double x, double y, double z, TriggerIndex index, PieceLookup lookup) {
        if (!index.hasPieceRegions() || dimension == null) {
            state.groups = List.of();
            state.pieceDimension = null;
            return List.of();
        }
        if (state.groups.isEmpty() || !dimension.equals(state.pieceDimension) || !stillInside(state.groups, x, y, z)) {
            state.groups = group(lookup == null ? List.of() : lookup.around(index.pieceStructures()), x, y, z);
            state.pieceDimension = dimension;
        }
        List<PieceFrame> current = new ArrayList<>();
        for (PieceGroup group : state.groups) {
            PieceFrame best = smallest(group.nearby(), x, y, z);
            if (best != null) {
                current.add(best);
            }
        }
        return current;
    }

    private static boolean stillInside(List<PieceGroup> groups, double x, double y, double z) {
        for (PieceGroup group : groups) {
            if (!group.primary().contains(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static List<PieceGroup> group(List<PieceFrame> found, double x, double y, double z) {
        if (found == null || found.isEmpty()) {
            return List.of();
        }
        Map<TbId, List<PieceFrame>> byStructure = new LinkedHashMap<>();
        for (PieceFrame frame : found) {
            byStructure.computeIfAbsent(frame.structure(), key -> new ArrayList<>()).add(frame);
        }
        List<PieceGroup> groups = new ArrayList<>();
        for (List<PieceFrame> frames : byStructure.values()) {
            PieceFrame primary = smallest(frames, x, y, z);
            if (primary == null) {
                continue;
            }
            List<PieceFrame> nearby = new ArrayList<>();
            for (PieceFrame frame : frames) {
                if (frame.intersects(primary)) {
                    nearby.add(frame);
                }
            }
            groups.add(new PieceGroup(primary, List.copyOf(nearby)));
        }
        return List.copyOf(groups);
    }

    static PieceFrame smallest(List<PieceFrame> frames, double x, double y, double z) {
        PieceFrame best = null;
        for (PieceFrame frame : frames) {
            if (frame.contains(x, y, z) && (best == null || frame.volume() < best.volume())) {
                best = frame;
            }
        }
        return best;
    }

    public List<PieceFrame> pieces(UUID player) {
        State state = players.get(player);
        return state == null ? List.of() : state.pieces;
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
            state.groups = List.of();
            state.pieceDimension = null;
            state.pieces = List.of();
        }
    }

    public void forget(UUID player) {
        players.remove(player);
    }

    public void clear() {
        players.clear();
    }
}
