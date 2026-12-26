package com.craisinlord.talkbox.core.relationship.state;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.ToDoubleFunction;

public final class RelationshipState {
    public static final int MAX_ENTRIES = 4_096;
    public static final long DAYS_PER_WEEK = 7L;
    public static final long NONE = -1L;

    public record NpcEntry(Double value, long giftDay, int giftDayCount, long giftWeek, int giftWeekCount, String lastGift, long changed) {
        public static final NpcEntry EMPTY = new NpcEntry(null, NONE, 0, NONE, 0, null, 0L);

        public NpcEntry {
            if (value != null && !Double.isFinite(value)) {
                value = null;
            }
            giftDayCount = Math.max(0, giftDayCount);
            giftWeekCount = Math.max(0, giftWeekCount);
        }

        public int giftsOn(long day) {
            return giftDay == day ? giftDayCount : 0;
        }

        public int giftsInWeek(long week) {
            return giftWeek == week ? giftWeekCount : 0;
        }

        public NpcEntry withValue(Double next, long time) {
            return new NpcEntry(next, giftDay, giftDayCount, giftWeek, giftWeekCount, lastGift, time);
        }

        public NpcEntry withGift(long day, String item) {
            long week = weekOf(day);
            return new NpcEntry(value, day, giftsOn(day) + 1, week, giftsInWeek(week) + 1, item, changed);
        }

        public boolean isBlank() {
            return value == null && giftDayCount == 0 && giftWeekCount == 0 && lastGift == null;
        }
    }

    public record FactionEntry(double value, long changed) {
        public FactionEntry {
            if (!Double.isFinite(value)) {
                value = 0;
            }
        }
    }

    private final Map<String, NpcEntry> npcs = new LinkedHashMap<>();
    private final Map<String, FactionEntry> factions = new LinkedHashMap<>();

    public static long weekOf(long day) {
        return Math.floorDiv(day, DAYS_PER_WEEK);
    }

    public NpcEntry npc(TbId npc) {
        NpcEntry entry = npcs.get(key(npc));
        return entry == null ? NpcEntry.EMPTY : entry;
    }

    public Optional<NpcEntry> findNpc(TbId npc) {
        return Optional.ofNullable(npcs.get(key(npc)));
    }

    public OptionalDouble affinity(TbId npc) {
        NpcEntry entry = npcs.get(key(npc));
        return entry == null || entry.value() == null ? OptionalDouble.empty() : OptionalDouble.of(entry.value());
    }

    public void setAffinity(TbId npc, double value, long time) {
        put(key(npc), npc(npc).withValue(value, time));
    }

    public boolean clearAffinity(TbId npc) {
        String key = key(npc);
        NpcEntry entry = npcs.get(key);
        if (entry == null || entry.value() == null) {
            return false;
        }
        NpcEntry cleared = entry.withValue(null, entry.changed());
        if (cleared.isBlank()) {
            npcs.remove(key);
        } else {
            npcs.put(key, cleared);
        }
        return true;
    }

    public void recordGift(TbId npc, long day, TbId item) {
        put(key(npc), npc(npc).withGift(day, item == null ? null : item.toString()));
    }

    public boolean removeNpc(TbId npc) {
        return npcs.remove(key(npc)) != null;
    }

    public OptionalDouble reputation(TbId faction) {
        FactionEntry entry = factions.get(key(faction));
        return entry == null ? OptionalDouble.empty() : OptionalDouble.of(entry.value());
    }

    public void setReputation(TbId faction, double value, long time) {
        String key = key(faction);
        factions.remove(key);
        factions.put(key, new FactionEntry(value, time));
        trim(factions);
    }

    public boolean removeFaction(TbId faction) {
        return factions.remove(key(faction)) != null;
    }

    public int clearNpcs() {
        int removed = npcs.size();
        npcs.clear();
        return removed;
    }

    public void mergeValues(RelationshipState from, ToDoubleFunction<TbId> npcStart, ToDoubleFunction<TbId> factionStart) {
        from.npcs.forEach((key, entry) -> {
            TbId id = TbId.tryParse(key, TbId.DEFAULT_NAMESPACE);
            if (id != null && entry.value() != null && entry.value() > affinity(id).orElse(npcStart.applyAsDouble(id))) {
                setAffinity(id, entry.value(), entry.changed());
            }
        });
        from.factions.forEach((key, entry) -> {
            TbId id = TbId.tryParse(key, TbId.DEFAULT_NAMESPACE);
            if (id != null && entry.value() > reputation(id).orElse(factionStart.applyAsDouble(id))) {
                setReputation(id, entry.value(), entry.changed());
            }
        });
    }

    public void clearValues() {
        npcs.replaceAll((key, entry) -> entry.withValue(null, entry.changed()));
        npcs.values().removeIf(NpcEntry::isBlank);
        factions.clear();
    }

    public boolean isEmpty() {
        return npcs.isEmpty() && factions.isEmpty();
    }

    public Map<String, NpcEntry> npcs() {
        return Collections.unmodifiableMap(npcs);
    }

    public Map<String, FactionEntry> factions() {
        return Collections.unmodifiableMap(factions);
    }

    void restoreNpc(String key, NpcEntry entry) {
        npcs.put(key, entry);
    }

    void restoreFaction(String key, FactionEntry entry) {
        factions.put(key, entry);
    }

    void trimAll() {
        trim(npcs);
        trim(factions);
    }

    private void put(String key, NpcEntry entry) {
        npcs.remove(key);
        npcs.put(key, entry);
        trim(npcs);
    }

    private static <V> void trim(Map<String, V> map) {
        while (map.size() > MAX_ENTRIES) {
            Iterator<String> oldest = map.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    private static String key(TbId id) {
        return Objects.requireNonNull(id, "id").toString();
    }
}
