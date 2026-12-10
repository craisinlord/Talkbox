package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerEventType;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.craisinlord.talkbox.core.world.Area;
import com.craisinlord.talkbox.core.world.PieceFrame;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class TriggerIndex {
    public static final TriggerIndex EMPTY = build(List.of());
    // under 64 regions a plain list scan is faster than the grid, numbers are a guess tho
    public static final int GRID_THRESHOLD = 64;
    public static final int CELL_SIZE = 64;
    public static final int MAX_CELLS_PER_REGION = 1_024;

    public record Entry(TriggerSet set, TriggerDefinition trigger, String ref, int order) {}

    private final List<Entry> all;
    private final Map<String, Entry> byRef;
    private final Map<TriggerEventType, List<Entry>> byType;
    private final Map<TbId, Regions> regionsByDimension;
    private final Regions anyDimension;
    private final List<Entry> pieceRegions;
    private final Set<String> pieceStructures;

    private TriggerIndex(List<Entry> all) {
        this.all = List.copyOf(all);
        Map<String, Entry> refs = new LinkedHashMap<>();
        Map<TriggerEventType, List<Entry>> types = new EnumMap<>(TriggerEventType.class);
        Map<TbId, List<Entry>> regionLists = new LinkedHashMap<>();
        List<Entry> anyList = new ArrayList<>();
        List<Entry> pieces = new ArrayList<>();
        Set<String> structures = new LinkedHashSet<>();
        for (Entry entry : all) {
            refs.put(entry.ref(), entry);
            types.computeIfAbsent(entry.trigger().type().family(), key -> new ArrayList<>()).add(entry);
            if (entry.trigger().event() instanceof TriggerEvent.Region region) {
                if (region.inPiece()) {
                    pieces.add(entry);
                    structures.add(region.piece().structure().toString());
                } else if (region.dimension() == null) {
                    anyList.add(entry);
                } else {
                    regionLists.computeIfAbsent(region.dimension(), key -> new ArrayList<>()).add(entry);
                }
            }
        }
        types.replaceAll((type, list) -> List.copyOf(list));
        this.byRef = Collections.unmodifiableMap(refs);
        this.byType = Collections.unmodifiableMap(types);
        Map<TbId, Regions> regions = new HashMap<>();
        regionLists.forEach((dimension, list) -> regions.put(dimension, new Regions(list)));
        this.regionsByDimension = Collections.unmodifiableMap(regions);
        this.anyDimension = new Regions(anyList);
        this.pieceRegions = List.copyOf(pieces);
        this.pieceStructures = Collections.unmodifiableSet(structures);
    }

    public static TriggerIndex build(Collection<TriggerSet> sets) {
        List<TriggerSet> sorted = new ArrayList<>(sets);
        sorted.sort(Comparator.comparing(TriggerSet::id));
        List<Entry> entries = new ArrayList<>();
        int order = 0;
        for (TriggerSet set : sorted) {
            for (TriggerDefinition trigger : set.triggers()) {
                entries.add(new Entry(set, trigger, set.ref(trigger), order++));
            }
        }
        return new TriggerIndex(entries);
    }

    public List<Entry> all() {
        return all;
    }

    public int size() {
        return all.size();
    }

    public boolean isEmpty() {
        return all.isEmpty();
    }

    public Optional<Entry> byRef(String ref) {
        Entry named = byRef.get(ref);
        return named != null ? Optional.of(named) : atPosition(ref);
    }

    private Optional<Entry> atPosition(String ref) {
        int separator = ref.lastIndexOf(TriggerSet.REF_SEPARATOR);
        if (separator < 0) {
            return Optional.empty();
        }
        String set = ref.substring(0, separator);
        List<Entry> entries = all.stream().filter(entry -> entry.set().id().toString().equals(set)).toList();
        return Keys.position(ref.substring(separator + 1), entries.size()).stream().mapToObj(entries::get).findFirst();
    }

    public List<Entry> forType(TriggerEventType type) {
        return byType.getOrDefault(type.family(), List.of());
    }

    public Set<String> regionsAt(TbId dimension, double x, double y, double z) {
        return regionsAt(dimension, x, y, z, List.of());
    }

    public boolean hasPieceRegions() {
        return !pieceRegions.isEmpty();
    }

    public Set<String> pieceStructures() {
        return pieceStructures;
    }

    public List<Entry> pieceRegions() {
        return pieceRegions;
    }

    public Set<String> regionsAt(TbId dimension, double x, double y, double z, List<PieceFrame> pieces) {
        Set<String> inside = new LinkedHashSet<>();
        Regions regions = dimension == null ? null : regionsByDimension.get(dimension);
        List<Entry> found = new ArrayList<>();
        if (regions != null) {
            regions.collect(x, y, z, found);
        }
        anyDimension.collect(x, y, z, found);
        if (!pieces.isEmpty()) {
            for (Entry entry : pieceRegions) {
                TriggerEvent.Region region = (TriggerEvent.Region) entry.trigger().event();
                if (region.dimension() != null && !region.dimension().equals(dimension)) {
                    continue;
                }
                for (PieceFrame piece : pieces) {
                    if (region.piece().contains(piece, x, y, z)) {
                        found.add(entry);
                        break;
                    }
                }
            }
        }
        found.sort(Comparator.comparingInt(Entry::order));
        for (Entry entry : found) {
            inside.add(entry.ref());
        }
        return inside;
    }

    private static final class Regions {
        private final List<Entry> list;
        private final Map<Long, List<Entry>> grid;
        private final List<Entry> large;

        private Regions(List<Entry> entries) {
            if (entries.size() <= GRID_THRESHOLD) {
                this.list = List.copyOf(entries);
                this.grid = null;
                this.large = List.of();
                return;
            }
            this.list = List.of();
            Map<Long, List<Entry>> cells = new HashMap<>();
            List<Entry> big = new ArrayList<>();
            for (Entry entry : entries) {
                Area area = ((TriggerEvent.Region) entry.trigger().event()).area();
                int x0 = cell(area.westX());
                int x1 = cell(area.eastX());
                int z0 = cell(area.northZ());
                int z1 = cell(area.southZ());
                long count = (long) (x1 - x0 + 1) * (z1 - z0 + 1);
                if (count > MAX_CELLS_PER_REGION) {
                    big.add(entry);
                    continue;
                }
                for (int cx = x0; cx <= x1; cx++) {
                    for (int cz = z0; cz <= z1; cz++) {
                        cells.computeIfAbsent(key(cx, cz), k -> new ArrayList<>()).add(entry);
                    }
                }
            }
            this.grid = cells;
            this.large = List.copyOf(big);
        }

        private void collect(double x, double y, double z, List<Entry> out) {
            if (grid == null) {
                test(list, x, y, z, out);
                return;
            }
            test(grid.getOrDefault(key(cell(x), cell(z)), List.of()), x, y, z, out);
            test(large, x, y, z, out);
        }

        private static void test(List<Entry> entries, double x, double y, double z, List<Entry> out) {
            for (Entry entry : entries) {
                if (((TriggerEvent.Region) entry.trigger().event()).area().contains(x, y, z)) {
                    out.add(entry);
                }
            }
        }

        private static int cell(double coordinate) {
            return Math.floorDiv((int) Math.floor(coordinate), CELL_SIZE);
        }

        private static long key(int cx, int cz) {
            return ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        }
    }
}
