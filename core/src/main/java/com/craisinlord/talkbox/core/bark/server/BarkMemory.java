package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

public final class BarkMemory {
    public static final String SECTION_KEY = "barks";
    public static final int SCHEMA = 1;
    public static final int MAX_ENTRIES = 4_096;
    public static final StateSection<BarkMemory> SECTION =
            StateSection.of(SECTION_KEY, BarkMemory::new, BarkMemory::decode, BarkMemory::encode);

    private static final String SCHEMA_FIELD = "schema";
    private static final String ENTRIES = "entries";
    private static final String COUNT = "n";
    private static final String LAST = "t";
    private static final String DAY = "d";
    private static final String DAY_COUNT = "dn";
    private static final String LINE = "l";

    public record Entry(int count, long lastTime, long day, int dayCount, String lastLine) {
        public Entry {
            count = Math.max(0, count);
            dayCount = Math.max(0, dayCount);
        }

        public int countOn(long today) {
            return day == today ? dayCount : 0;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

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

    public String lastLine(String ref) {
        Entry entry = entries.get(ref);
        return entry == null ? null : entry.lastLine();
    }

    public void record(String ref, long gameTime, long day, String lineKey) {
        Objects.requireNonNull(ref, "ref");
        Entry previous = entries.remove(ref);
        int count = previous == null ? 1 : previous.count() + 1;
        int dayCount = previous == null ? 1 : previous.countOn(day) + 1;
        entries.put(ref, new Entry(count, gameTime, day, dayCount, lineKey));
        trim();
    }

    public boolean forget(String ref) {
        return entries.remove(ref) != null;
    }

    public int forgetPrefix(String prefix) {
        int removed = 0;
        Iterator<String> keys = entries.keySet().iterator();
        while (keys.hasNext()) {
            if (keys.next().startsWith(prefix)) {
                keys.remove();
                removed++;
            }
        }
        return removed;
    }

    public void clear() {
        entries.clear();
    }

    public int size() {
        return entries.size();
    }

    public Map<String, Entry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    public static BarkMemory decode(JsonObject json) {
        BarkMemory memory = new BarkMemory();
        JsonElement schema = json.get(SCHEMA_FIELD);
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("Bark memory schema " + schema.getAsInt() + " is newer than " + SCHEMA);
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
            JsonElement line = obj.get(LINE);
            memory.entries.put(e.getKey(), new Entry(
                    intOf(obj, COUNT),
                    longOf(obj, LAST),
                    longOf(obj, DAY),
                    intOf(obj, DAY_COUNT),
                    line != null && line.isJsonPrimitive() ? line.getAsString() : null));
        }
        memory.trim();
        return memory;
    }

    public static JsonObject encode(BarkMemory memory) {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA_FIELD, SCHEMA);
        JsonObject entries = new JsonObject();
        memory.entries.forEach((ref, entry) -> {
            JsonObject obj = new JsonObject();
            obj.addProperty(COUNT, entry.count());
            obj.addProperty(LAST, entry.lastTime());
            obj.addProperty(DAY, entry.day());
            obj.addProperty(DAY_COUNT, entry.dayCount());
            if (entry.lastLine() != null) {
                obj.addProperty(LINE, entry.lastLine());
            }
            entries.add(ref, obj);
        });
        json.add(ENTRIES, entries);
        return json;
    }

    private void trim() {
        while (entries.size() > MAX_ENTRIES) {
            Iterator<String> oldest = entries.keySet().iterator();
            oldest.next();
            oldest.remove();
        }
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
