package com.craisinlord.talkbox.core.battle.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class BattleMemory {
    public static final String SECTION_KEY = "battles";
    public static final int SCHEMA = 1;
    public static final int MAX_PLAYERS = 4_096;
    public static final int MAX_STRAYS = 256;
    public static final StateSection<BattleMemory> SECTION = StateSection.of(SECTION_KEY, BattleMemory::new, BattleMemory::decode, BattleMemory::encode);

    public record Record(int started, int won, int lost) {
        public static final Record NONE = new Record(0, 0, 0);
    }

    private final Map<UUID, JsonObject> runs = new LinkedHashMap<>();
    private final Map<UUID, Map<TbId, Record>> records = new LinkedHashMap<>();
    private final Set<String> leftovers = new LinkedHashSet<>();
    private final Set<String> strays = new LinkedHashSet<>();
    private final Map<TbId, CombatSide> sides = new LinkedHashMap<>();
    private final Map<TbId, Hidden> hidden = new LinkedHashMap<>();
    private final Map<UUID, Map<TbId, Integer>> escapes = new LinkedHashMap<>();

    public record Hidden(UUID player, long untilTick) {}

    public Optional<CombatSide> side(TbId npc) {
        return Optional.ofNullable(sides.get(npc));
    }

    public void side(TbId npc, CombatSide side) {
        if (side == null) {
            sides.remove(npc);
        } else {
            sides.put(npc, side);
        }
    }

    public Map<TbId, CombatSide> sides() {
        return Collections.unmodifiableMap(sides);
    }

    public Optional<Hidden> hidden(TbId npc) {
        return Optional.ofNullable(hidden.get(npc));
    }

    public void hide(TbId npc, Hidden entry) {
        if (entry == null) {
            hidden.remove(npc);
        } else {
            hidden.put(npc, entry);
        }
    }

    public Map<TbId, Hidden> allHidden() {
        return Collections.unmodifiableMap(hidden);
    }

    public int escapes(UUID player, TbId npc) {
        Map<TbId, Integer> mine = escapes.get(player);
        return mine == null ? 0 : mine.getOrDefault(npc, 0);
    }

    public void escaped(UUID player, TbId npc) {
        escapes.computeIfAbsent(player, key -> new LinkedHashMap<>()).merge(npc, 1, Integer::sum);
        while (escapes.size() > MAX_PLAYERS) {
            escapes.remove(escapes.keySet().iterator().next());
        }
    }

    public Map<UUID, JsonObject> runs() {
        return Collections.unmodifiableMap(runs);
    }

    public void putRun(UUID run, JsonObject json) {
        runs.put(run, json.deepCopy());
    }

    public void removeRun(UUID run) {
        runs.remove(run);
    }

    public Record record(UUID player, TbId battle) {
        Map<TbId, Record> mine = records.get(player);
        return mine == null ? Record.NONE : mine.getOrDefault(battle, Record.NONE);
    }

    public void count(UUID player, TbId battle, int started, int won, int lost) {
        Record old = record(player, battle);
        records.computeIfAbsent(player, key -> new LinkedHashMap<>())
                .put(battle, new Record(old.started() + started, old.won() + won, old.lost() + lost));
        while (records.size() > MAX_PLAYERS) {
            records.remove(records.keySet().iterator().next());
        }
    }

    public Set<String> leftovers() {
        return Collections.unmodifiableSet(leftovers);
    }

    public void addLeftover(String tag) {
        leftovers.add(tag);
    }

    public void removeLeftover(String tag) {
        leftovers.remove(tag);
    }

    public Set<String> strays() {
        return Collections.unmodifiableSet(strays);
    }

    public void addStray(String entity) {
        strays.add(entity);
        while (strays.size() > MAX_STRAYS) {
            strays.remove(strays.iterator().next());
        }
    }

    public void removeStray(String entity) {
        strays.remove(entity);
    }

    public static BattleMemory decode(JsonObject json) {
        BattleMemory memory = new BattleMemory();
        JsonElement schema = json.get("schema");
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("Battle memory schema " + schema.getAsInt() + " is newer than " + SCHEMA);
        }
        if (json.has("runs") && json.get("runs").isJsonArray()) {
            for (JsonElement each : json.getAsJsonArray("runs")) {
                if (each.isJsonObject() && each.getAsJsonObject().has("id")) {
                    try {
                        memory.runs.put(UUID.fromString(each.getAsJsonObject().get("id").getAsString()), each.getAsJsonObject().deepCopy());
                    } catch (IllegalArgumentException e) {
                        continue;
                    }
                }
            }
        }
        if (json.has("records") && json.get("records").isJsonObject()) {
            for (Map.Entry<String, JsonElement> player : json.getAsJsonObject("records").entrySet()) {
                UUID id;
                try {
                    id = UUID.fromString(player.getKey());
                } catch (IllegalArgumentException e) {
                    continue;
                }
                if (!player.getValue().isJsonObject()) {
                    continue;
                }
                for (Map.Entry<String, JsonElement> battle : player.getValue().getAsJsonObject().entrySet()) {
                    TbId battleId = TbId.tryParse(battle.getKey(), TbId.DEFAULT_NAMESPACE);
                    if (battleId == null || !battle.getValue().isJsonArray() || battle.getValue().getAsJsonArray().size() != 3) {
                        continue;
                    }
                    JsonArray counts = battle.getValue().getAsJsonArray();
                    memory.count(id, battleId, counts.get(0).getAsInt(), counts.get(1).getAsInt(), counts.get(2).getAsInt());
                }
            }
        }
        if (json.has("leftovers") && json.get("leftovers").isJsonArray()) {
            for (JsonElement each : json.getAsJsonArray("leftovers")) {
                memory.leftovers.add(each.getAsString());
            }
        }
        if (json.has("strays") && json.get("strays").isJsonArray()) {
            for (JsonElement each : json.getAsJsonArray("strays")) {
                if (each.isJsonPrimitive()) {
                    memory.addStray(each.getAsString());
                }
            }
        }
        if (json.has("sides") && json.get("sides").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("sides").entrySet()) {
                TbId npc = TbId.tryParse(entry.getKey(), TbId.DEFAULT_NAMESPACE);
                CombatSide side = entry.getValue().isJsonPrimitive() ? CombatSide.byName(entry.getValue().getAsString()) : null;
                if (npc != null && side != null) {
                    memory.sides.put(npc, side);
                }
            }
        }
        if (json.has("hidden") && json.get("hidden").isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("hidden").entrySet()) {
                TbId npc = TbId.tryParse(entry.getKey(), TbId.DEFAULT_NAMESPACE);
                if (npc == null || !entry.getValue().isJsonObject()) {
                    continue;
                }
                JsonObject obj = entry.getValue().getAsJsonObject();
                UUID player = uuid(obj.has("player") ? obj.get("player").getAsString() : null);
                memory.hidden.put(npc, new Hidden(player, obj.has("until") ? obj.get("until").getAsLong() : 0));
            }
        }
        if (json.has("escapes") && json.get("escapes").isJsonObject()) {
            for (Map.Entry<String, JsonElement> player : json.getAsJsonObject("escapes").entrySet()) {
                UUID id = uuid(player.getKey());
                if (id == null || !player.getValue().isJsonObject()) {
                    continue;
                }
                for (Map.Entry<String, JsonElement> npc : player.getValue().getAsJsonObject().entrySet()) {
                    TbId npcId = TbId.tryParse(npc.getKey(), TbId.DEFAULT_NAMESPACE);
                    if (npcId != null && npc.getValue().isJsonPrimitive()) {
                        memory.escapes.computeIfAbsent(id, key -> new LinkedHashMap<>()).put(npcId, npc.getValue().getAsInt());
                    }
                }
            }
        }
        return memory;
    }

    public static JsonObject encode(BattleMemory memory) {
        JsonObject json = new JsonObject();
        json.addProperty("schema", SCHEMA);
        JsonArray runs = new JsonArray();
        memory.runs.values().forEach(run -> runs.add(run.deepCopy()));
        json.add("runs", runs);
        JsonObject records = new JsonObject();
        memory.records.forEach((player, battles) -> {
            JsonObject mine = new JsonObject();
            battles.forEach((battle, record) -> {
                JsonArray counts = new JsonArray();
                counts.add(record.started());
                counts.add(record.won());
                counts.add(record.lost());
                mine.add(battle.toString(), counts);
            });
            records.add(player.toString(), mine);
        });
        json.add("records", records);
        JsonArray leftovers = new JsonArray();
        memory.leftovers.forEach(leftovers::add);
        json.add("leftovers", leftovers);
        if (!memory.strays.isEmpty()) {
            JsonArray strays = new JsonArray();
            memory.strays.forEach(strays::add);
            json.add("strays", strays);
        }
        JsonObject sides = new JsonObject();
        memory.sides.forEach((npc, side) -> sides.addProperty(npc.toString(), side.serializedName()));
        json.add("sides", sides);
        JsonObject hidden = new JsonObject();
        memory.hidden.forEach((npc, entry) -> {
            JsonObject obj = new JsonObject();
            if (entry.player() != null) {
                obj.addProperty("player", entry.player().toString());
            }
            obj.addProperty("until", entry.untilTick());
            hidden.add(npc.toString(), obj);
        });
        json.add("hidden", hidden);
        JsonObject escapes = new JsonObject();
        memory.escapes.forEach((player, counts) -> {
            JsonObject mine = new JsonObject();
            counts.forEach((npc, count) -> mine.addProperty(npc.toString(), count));
            escapes.add(player.toString(), mine);
        });
        json.add("escapes", escapes);
        return json;
    }

    private static UUID uuid(String text) {
        if (text == null) {
            return null;
        }
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public List<UUID> runIds() {
        return new ArrayList<>(runs.keySet());
    }
}
