package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public final class WorldState implements TrackedState {
    private static final int AREA_SHIFT = 6;
    private static final double BLOCK_CENTER = 0.5;

    private final DirtyTracker dirty = new DirtyTracker();
    private final Map<BlockLocation, TbId> bindings = new LinkedHashMap<>();
    private final Map<BlockLocation, TbId> bindingView = Collections.unmodifiableMap(bindings);
    private final Map<Area, Map<BlockLocation, TbId>> areas = new HashMap<>();
    private final SectionStore sections = new SectionStore(dirty::markDirty);

    private record Area(TbId dimension, int x, int z) {
        static Area of(BlockLocation location) {
            return new Area(location.dimension(), location.x() >> AREA_SHIFT, location.z() >> AREA_SHIFT);
        }
    }

    @Override
    public DirtyTracker dirty() {
        return dirty;
    }

    @Override
    public SectionStore sections() {
        return sections;
    }

    public void bind(BlockLocation location, TbId npc) {
        Objects.requireNonNull(location, "location");
        Objects.requireNonNull(npc, "npc");
        if (!npc.equals(bindings.put(location, npc))) {
            areas.computeIfAbsent(Area.of(location), key -> new LinkedHashMap<>()).put(location, npc);
            dirty.markDirty();
        }
    }

    public boolean unbind(BlockLocation location) {
        boolean removed = bindings.remove(location) != null;
        if (removed) {
            Map<BlockLocation, TbId> area = areas.get(Area.of(location));
            if (area != null && area.remove(location) != null && area.isEmpty()) {
                areas.remove(Area.of(location));
            }
            dirty.markDirty();
        }
        return removed;
    }

    public Map<BlockLocation, TbId> bindingsNear(TbId dimension, double x, double y, double z, double radius) {
        if (areas.isEmpty() || !(radius >= 0)) {
            return Map.of();
        }
        Map<BlockLocation, TbId> near = new LinkedHashMap<>();
        double maxSqr = radius * radius;
        int maxX = (int) Math.floor(x + radius) >> AREA_SHIFT;
        int maxZ = (int) Math.floor(z + radius) >> AREA_SHIFT;
        for (int areaX = (int) Math.floor(x - radius - 1) >> AREA_SHIFT; areaX <= maxX; areaX++) {
            for (int areaZ = (int) Math.floor(z - radius - 1) >> AREA_SHIFT; areaZ <= maxZ; areaZ++) {
                areas.getOrDefault(new Area(dimension, areaX, areaZ), Map.of()).forEach((location, npc) -> {
                    double dx = location.x() + BLOCK_CENTER - x;
                    double dy = location.y() + BLOCK_CENTER - y;
                    double dz = location.z() + BLOCK_CENTER - z;
                    if (dx * dx + dy * dy + dz * dz <= maxSqr) {
                        near.put(location, npc);
                    }
                });
            }
        }
        return near;
    }

    public Optional<TbId> binding(BlockLocation location) {
        return Optional.ofNullable(bindings.get(location));
    }

    public List<BlockLocation> locationsOf(TbId npc) {
        return bindings.entrySet().stream()
                .filter(entry -> entry.getValue().equals(npc))
                .map(Map.Entry::getKey)
                .collect(Collectors.toUnmodifiableList());
    }

    public Map<BlockLocation, TbId> bindings() {
        return bindingView;
    }

    public boolean resetSection(String key) {
        return sections.reset(key);
    }
}
