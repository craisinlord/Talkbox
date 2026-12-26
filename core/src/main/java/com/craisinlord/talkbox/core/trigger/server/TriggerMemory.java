package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;

public final class TriggerMemory {
    public static final String SECTION_KEY = "triggers";
    public static final int SCHEMA = 1;
    public static final int MAX_ENTRIES = 4_096;
    public static final int MAX_UNFINISHED = 64;
    public static final StateSection<TriggerMemory> SECTION =
            StateSection.of(SECTION_KEY, TriggerMemory::new, TriggerMemory::decode, TriggerMemory::encode);

    private static final String SCHEMA_FIELD = "schema";
    private static final String ENTRIES = "entries";
    private static final String JOINED = "joined";
    private static final String FIRST = "first";
    private static final String DEATH = "death";
    private static final String DAMAGE = "damage";
    private static final String DAMAGE_TAGS = "damage_tags";
    private static final String KILLER = "killer";
    private static final String KILLER_TAGS = "killer_tags";
    private static final String RESPAWNED = "respawned";
    private static final String UNFINISHED = "unfinished";
    private static final String SEQUENCE = "sequence";
    private static final String STEPS = "steps";
    private static final String RAN = "ran";
    private static final String PASSED = "passed";
    private static final String COUNT = "n";
    private static final String LAST = "t";
    private static final String DAY = "d";
    private static final String DAY_COUNT = "dn";

    public record Entry(int count, long lastTime, long day, int dayCount) {
        public Entry {
            count = Math.max(0, count);
            dayCount = Math.max(0, dayCount);
        }

        public int countOn(long today) {
            return day == today ? dayCount : 0;
        }
    }

    public record PendingDeath(Occurrence.Died died, boolean respawned) {
        public PendingDeath {
            Objects.requireNonNull(died, "died");
        }
    }

    public record Unfinished(TbId sequence, int steps, Set<Integer> ran, Set<Integer> passed) {
        public static final Unfinished NOT_STARTED = new Unfinished(null, 0, Set.of(), Set.of());

        public Unfinished {
            ran = Set.copyOf(ran);
            passed = Set.copyOf(passed);
        }

        public boolean begun() {
            return sequence != null;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private final Map<String, Unfinished> unfinished = new LinkedHashMap<>();
    private final Set<String> unplayedFirst = new LinkedHashSet<>();
    private long joined = -1L;
    private PendingDeath death;

    public Optional<Entry> entry(String ref) {
        return Optional.ofNullable(entries.get(ref));
    }

    public int count(String ref) {
        Entry entry = entries.get(ref);
        return entry == null ? 0 : entry.count();
    }

    public int countOn(String ref, long day) {
        Entry entry = entries.get(ref);
        return entry == null ? 0 : entry.countOn(day);
    }

    public OptionalLong lastTime(String ref) {
        Entry entry = entries.get(ref);
        return entry == null ? OptionalLong.empty() : OptionalLong.of(entry.lastTime());
    }

    public void record(String ref, long gameTime, long day) {
        Objects.requireNonNull(ref, "ref");
        Entry previous = entries.remove(ref);
        int count = previous == null ? 1 : previous.count() + 1;
        int dayCount = previous == null ? 1 : previous.countOn(day) + 1;
        entries.put(ref, new Entry(count, gameTime, day, dayCount));
        trim();
    }

    public boolean joined() {
        return joined >= 0;
    }

    public long joinedAt() {
        return joined;
    }

    public void markJoined(long gameTime) {
        joined = Math.max(0, gameTime);
    }

    public Optional<PendingDeath> pendingDeath() {
        return Optional.ofNullable(death);
    }

    public boolean setPendingDeath(PendingDeath pending) {
        boolean changed = !Objects.equals(death, pending);
        death = pending;
        return changed;
    }

    public Map<String, Unfinished> unfinished() {
        return Collections.unmodifiableMap(unfinished);
    }

    public boolean setUnfinished(String ref, Unfinished value) {
        if (value == null) {
            return unfinished.remove(ref) != null;
        }
        if (!unfinished.containsKey(ref) && unfinished.size() >= MAX_UNFINISHED) {
            return false;
        }
        return !value.equals(unfinished.put(ref, value));
    }

    public Set<String> unplayedFirst() {
        return Collections.unmodifiableSet(unplayedFirst);
    }

    public boolean setUnplayedFirst(String ref, boolean unplayed) {
        if (!unplayed) {
            return unplayedFirst.remove(ref);
        }
        return unplayedFirst.size() < MAX_ENTRIES && unplayedFirst.add(ref);
    }

    public boolean forget(String ref) {
        unplayedFirst.remove(ref);
        unfinished.remove(ref);
        return entries.remove(ref) != null;
    }

    public int forgetPrefix(String prefix) {
        int removed = 0;
        unplayedFirst.removeIf(ref -> ref.startsWith(prefix));
        unfinished.keySet().removeIf(ref -> ref.startsWith(prefix));
        Iterator<String> keys = entries.keySet().iterator();
        while (keys.hasNext()) {
            if (keys.next().startsWith(prefix)) {
                keys.remove();
                removed++;
            }
        }
        return removed;
    }

    public int clear() {
        int removed = entries.size();
        death = null;
        unplayedFirst.clear();
        unfinished.clear();
        entries.clear();
        return removed;
    }

    public int size() {
        return entries.size();
    }

    public Map<String, Entry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    public static TriggerMemory decode(JsonObject json) {
        TriggerMemory memory = new TriggerMemory();
        JsonElement schema = json.get(SCHEMA_FIELD);
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("Trigger memory schema " + schema.getAsInt() + " is newer than " + SCHEMA);
        }
        JsonElement joined = json.get(JOINED);
        if (joined != null && joined.isJsonPrimitive()) {
            memory.joined = joined.getAsLong();
        }
        JsonElement first = json.get(FIRST);
        if (first != null && first.isJsonArray()) {
            for (JsonElement ref : first.getAsJsonArray()) {
                if (ref.isJsonPrimitive()) {
                    memory.setUnplayedFirst(ref.getAsString(), true);
                }
            }
        }
        JsonElement death = json.get(DEATH);
        if (death != null && death.isJsonObject()) {
            JsonObject obj = death.getAsJsonObject();
            memory.death = new PendingDeath(new Occurrence.Died(idOf(obj, DAMAGE), idsOf(obj, DAMAGE_TAGS), idOf(obj, KILLER),
                    idsOf(obj, KILLER_TAGS)), obj.has(RESPAWNED));
        }
        JsonElement unfinished = json.get(UNFINISHED);
        if (unfinished != null && unfinished.isJsonObject()) {
            for (Map.Entry<String, JsonElement> e : unfinished.getAsJsonObject().entrySet()) {
                if (e.getValue().isJsonObject()) {
                    memory.setUnfinished(e.getKey(), unfinishedOf(e.getValue().getAsJsonObject()));
                }
            }
        }
        JsonElement entries = json.get(ENTRIES);
        if (entries == null || !entries.isJsonObject()) {
            return memory;
        }
        for (Map.Entry<String, JsonElement> e : entries.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getValue().getAsJsonObject();
            memory.entries.put(e.getKey(), new Entry(intOf(obj, COUNT), longOf(obj, LAST), longOf(obj, DAY), intOf(obj, DAY_COUNT)));
        }
        memory.trim();
        return memory;
    }

    public static JsonObject encode(TriggerMemory memory) {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA_FIELD, SCHEMA);
        if (memory.joined >= 0) {
            json.addProperty(JOINED, memory.joined);
        }
        if (!memory.unplayedFirst.isEmpty()) {
            JsonArray first = new JsonArray();
            memory.unplayedFirst.forEach(first::add);
            json.add(FIRST, first);
        }
        if (memory.death != null) {
            json.add(DEATH, encode(memory.death));
        }
        if (!memory.unfinished.isEmpty()) {
            JsonObject unfinished = new JsonObject();
            memory.unfinished.forEach((ref, value) -> unfinished.add(ref, encode(value)));
            json.add(UNFINISHED, unfinished);
        }
        JsonObject entries = new JsonObject();
        memory.entries.forEach((ref, entry) -> {
            JsonObject obj = new JsonObject();
            obj.addProperty(COUNT, entry.count());
            obj.addProperty(LAST, entry.lastTime());
            obj.addProperty(DAY, entry.day());
            obj.addProperty(DAY_COUNT, entry.dayCount());
            entries.add(ref, obj);
        });
        json.add(ENTRIES, entries);
        return json;
    }

    private static JsonObject encode(Unfinished value) {
        JsonObject json = new JsonObject();
        if (value.begun()) {
            json.addProperty(SEQUENCE, value.sequence().toString());
            json.addProperty(STEPS, value.steps());
            json.add(RAN, encodeSteps(value.ran()));
            if (!value.passed().isEmpty()) {
                json.add(PASSED, encodeSteps(value.passed()));
            }
        }
        return json;
    }

    private static JsonArray encodeSteps(Set<Integer> steps) {
        JsonArray array = new JsonArray();
        steps.stream().sorted().forEach(array::add);
        return array;
    }

    private static Unfinished unfinishedOf(JsonObject json) {
        TbId sequence = idOf(json, SEQUENCE);
        if (sequence == null) {
            return Unfinished.NOT_STARTED;
        }
        return new Unfinished(sequence, intOf(json, STEPS), stepsOf(json, RAN), stepsOf(json, PASSED));
    }

    private static Set<Integer> stepsOf(JsonObject json, String key) {
        Set<Integer> found = new HashSet<>();
        JsonElement steps = json.get(key);
        if (steps != null && steps.isJsonArray()) {
            for (JsonElement step : steps.getAsJsonArray()) {
                if (step.isJsonPrimitive()) {
                    found.add(step.getAsInt());
                }
            }
        }
        return found;
    }

    private static JsonObject encode(PendingDeath pending) {
        JsonObject json = new JsonObject();
        Occurrence.Died died = pending.died();
        if (died.damageType() != null) {
            json.addProperty(DAMAGE, died.damageType().toString());
            json.add(DAMAGE_TAGS, encode(died.damageTags()));
        }
        if (died.killerType() != null) {
            json.addProperty(KILLER, died.killerType().toString());
            json.add(KILLER_TAGS, encode(died.killerTags()));
        }
        if (pending.respawned()) {
            json.addProperty(RESPAWNED, true);
        }
        return json;
    }

    private static JsonArray encode(Set<TbId> ids) {
        JsonArray array = new JsonArray();
        ids.forEach(id -> array.add(id.toString()));
        return array;
    }

    private void trim() {
        while (entries.size() > MAX_ENTRIES) {
            Iterator<String> oldest = entries.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
    }

    private static TbId idOf(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return value != null && value.isJsonPrimitive() ? TbId.tryParse(value.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
    }

    private static Set<TbId> idsOf(JsonObject obj, String key) {
        Set<TbId> ids = new HashSet<>();
        JsonElement value = obj.get(key);
        if (value != null && value.isJsonArray()) {
            for (JsonElement each : value.getAsJsonArray()) {
                TbId id = each.isJsonPrimitive() ? TbId.tryParse(each.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
                if (id != null) {
                    ids.add(id);
                }
            }
        }
        return ids;
    }

    private static int intOf(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsInt() : 0;
    }

    private static long longOf(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsLong() : 0L;
    }
}
