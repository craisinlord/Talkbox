package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

public final class BehaviorMemory {
    public static final String SECTION_KEY = "npc_behavior";
    public static final int SCHEMA = 1;
    public static final int MAX_ENTRIES = 4_096;
    public static final StateSection<BehaviorMemory> SECTION =
            StateSection.of(SECTION_KEY, BehaviorMemory::new, BehaviorMemory::decode, BehaviorMemory::encode);

    private static final String SCHEMA_FIELD = "schema";
    private static final String ENTRIES = "entries";
    private static final String NPC = "npc";
    private static final String SPAWN = "spawn";
    private static final String HOME = "home";
    private static final String OVERRIDE = "override";
    private static final String DIRECTIVE = "directive";
    private static final String SEEN = "seen";
    private static final String POS = "pos";
    private static final String DIMENSION = "dim";
    private static final String SHIP = "ship";
    private static final String SET = "set";

    private static final long GONE = -1L;

    public record Entry(TbId npc, PlaceRef.Point spawnHome, PlaceRef.Point customHome, JsonObject override, JsonObject directive, long lastSeen) {
        public Entry {
            Objects.requireNonNull(npc, "npc");
            override = override == null ? null : override.deepCopy();
            directive = directive == null ? null : directive.deepCopy();
        }

        public boolean isCustomized() {
            return customHome != null || override != null || directive != null;
        }

        private boolean isGone() {
            return lastSeen == GONE;
        }
    }

    private final Map<String, Entry> entries = new LinkedHashMap<>();

    public Optional<Entry> entry(String entity) {
        return Optional.ofNullable(entries.get(entity));
    }

    public void put(String entity, Entry entry) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(entry, "entry");
        entries.remove(entity);
        entries.put(entity, entry);
        trim();
    }

    public void markGone(String entity) {
        entries.computeIfPresent(entity, (key, e) -> new Entry(e.npc(), e.spawnHome(), e.customHome(), e.override(), e.directive(), GONE));
    }

    public boolean remove(String entity) {
        return entries.remove(entity) != null;
    }

    public int size() {
        return entries.size();
    }

    public Map<String, Entry> entries() {
        return Collections.unmodifiableMap(entries);
    }

    public static BehaviorMemory decode(JsonObject json) {
        BehaviorMemory memory = new BehaviorMemory();
        JsonElement schema = json.get(SCHEMA_FIELD);
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("NPC behavior memory schema " + schema.getAsInt() + " is newer than " + SCHEMA);
        }
        JsonElement list = json.get(ENTRIES);
        if (list == null || !list.isJsonObject()) {
            return memory;
        }
        java.util.List<Map.Entry<String, Entry>> decoded = new java.util.ArrayList<>();
        for (Map.Entry<String, JsonElement> e : list.getAsJsonObject().entrySet()) {
            if (!e.getValue().isJsonObject()) {
                continue;
            }
            JsonObject obj = e.getValue().getAsJsonObject();
            JsonElement npc = obj.get(NPC);
            TbId id = npc != null && npc.isJsonPrimitive() ? TbId.tryParse(npc.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
            if (id == null) {
                continue;
            }
            JsonElement seen = obj.get(SEEN);
            decoded.add(Map.entry(e.getKey(), new Entry(id, point(obj.get(SPAWN)), point(obj.get(HOME)), object(obj.get(OVERRIDE)),
                    object(obj.get(DIRECTIVE)), seen != null && seen.isJsonPrimitive() ? seen.getAsLong() : 0L)));
        }
        decoded.sort((a, b) -> Long.compare(a.getValue().lastSeen(), b.getValue().lastSeen()));
        decoded.forEach(e -> memory.entries.put(e.getKey(), e.getValue()));
        memory.trim();
        return memory;
    }

    public static JsonObject encode(BehaviorMemory memory) {
        JsonObject json = new JsonObject();
        json.addProperty(SCHEMA_FIELD, SCHEMA);
        JsonObject list = new JsonObject();
        memory.entries.forEach((entity, entry) -> {
            JsonObject obj = new JsonObject();
            obj.addProperty(NPC, entry.npc().toString());
            if (entry.spawnHome() != null) {
                obj.add(SPAWN, point(entry.spawnHome(), false));
            }
            if (entry.customHome() != null) {
                obj.add(HOME, point(entry.customHome(), true));
            }
            if (entry.override() != null) {
                obj.add(OVERRIDE, entry.override().deepCopy());
            }
            if (entry.directive() != null) {
                obj.add(DIRECTIVE, entry.directive().deepCopy());
            }
            obj.addProperty(SEEN, entry.lastSeen());
            list.add(entity, obj);
        });
        json.add(ENTRIES, list);
        return json;
    }

    public static JsonObject point(PlaceRef.Point point, boolean set) {
        JsonObject obj = new JsonObject();
        obj.add(POS, vec(point.pos()));
        if (point.dimension() != null) {
            obj.addProperty(DIMENSION, point.dimension().toString());
        }
        if (point.ship() != null) {
            obj.addProperty(SHIP, point.ship());
        }
        if (set) {
            obj.addProperty(SET, true);
        }
        return obj;
    }

    public static PlaceRef.Point point(JsonElement json) {
        if (json == null || !json.isJsonObject()) {
            return null;
        }
        JsonObject obj = json.getAsJsonObject();
        Vec3 pos = vec(obj.get(POS));
        if (pos == null) {
            return null;
        }
        JsonElement dim = obj.get(DIMENSION);
        TbId dimension = dim != null && dim.isJsonPrimitive() ? TbId.tryParse(dim.getAsString(), "minecraft") : null;
        JsonElement ship = obj.get(SHIP);
        return new PlaceRef.Point(pos, dimension, ship != null && ship.isJsonPrimitive() ? ship.getAsString() : null);
    }

    static JsonArray vec(Vec3 vec) {
        JsonArray array = new JsonArray();
        array.add(vec.x());
        array.add(vec.y());
        array.add(vec.z());
        return array;
    }

    static Vec3 vec(JsonElement json) {
        if (json == null || !json.isJsonArray() || json.getAsJsonArray().size() != 3) {
            return null;
        }
        JsonArray array = json.getAsJsonArray();
        for (JsonElement element : array) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
                return null;
            }
        }
        Vec3 vec = new Vec3(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
        return vec.isFinite() ? vec : null;
    }

    private static JsonObject object(JsonElement json) {
        return json != null && json.isJsonObject() ? json.getAsJsonObject() : null;
    }

    private int drop(int excess, Predicate<Entry> choice) {
        int left = excess;
        Iterator<Entry> oldest = entries.values().iterator();
        while (left > 0 && oldest.hasNext()) {
            if (choice.test(oldest.next())) {
                oldest.remove();
                left--;
            }
        }
        return left;
    }

    private void trim() {
        int excess = entries.size() - MAX_ENTRIES;
        if (excess <= 0) {
            return;
        }
        excess = drop(excess, entry -> entry.isGone() && !entry.isCustomized());
        excess = drop(excess, entry -> !entry.isCustomized());
        drop(excess, entry -> true);
    }
}
