package com.craisinlord.talkbox.core.respawn;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.server.BehaviorMemory;
import com.craisinlord.talkbox.core.state.store.StateSection;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public final class RespawnMemory {
    public static final String SECTION_KEY = "npc_respawn";
    public static final int SCHEMA = 1;
    public static final int MAX_LIVING = 4_096;
    public static final int MAX_GONE = 4_096;
    public static final long NO_DAY = -1L;
    public static final StateSection<RespawnMemory> SECTION =
            StateSection.of(SECTION_KEY, RespawnMemory::new, RespawnMemory::decode, RespawnMemory::encode);

    public record Dead(PlaceRef.Point place, PlaceRef.Point spawnHome, PlaceRef.Point customHome, boolean fell, long dueTick, long diedDay,
            long dueDay, boolean usedUp, String snapshot) {
        public Dead {
            Objects.requireNonNull(place, "place");
            Objects.requireNonNull(snapshot, "snapshot");
        }

        public boolean isDue(long gameTime, long day) {
            return dueDay == NO_DAY ? gameTime >= dueTick : day >= dueDay || day < diedDay;
        }
    }

    public record Body(TbId npc, int life, boolean confirmed, Dead dead) {
        public Body {
            Objects.requireNonNull(npc, "npc");
        }

        public boolean isDead() {
            return dead != null;
        }

        public Body alive(int lives, boolean sure) {
            return new Body(npc, lives, sure, null);
        }
    }

    private final Map<String, Body> bodies = new LinkedHashMap<>();
    private final Set<TbId> gone = new LinkedHashSet<>();

    public Optional<Body> body(String entity) {
        return Optional.ofNullable(bodies.get(entity));
    }

    public Map<String, Body> bodies() {
        return Collections.unmodifiableMap(bodies);
    }

    public void put(String entity, Body body) {
        Objects.requireNonNull(entity, "entity");
        Objects.requireNonNull(body, "body");
        bodies.remove(entity);
        bodies.put(entity, body);
        trimLiving();
    }

    public boolean remove(String entity) {
        return bodies.remove(entity) != null;
    }

    public boolean hasDead(TbId npc) {
        return bodies.values().stream().anyMatch(body -> body.isDead() && body.npc().equals(npc));
    }

    public boolean isGone(TbId npc) {
        return gone.contains(npc);
    }

    public boolean markGone(TbId npc) {
        boolean added = gone.add(npc);
        Iterator<TbId> oldest = gone.iterator();
        while (gone.size() > MAX_GONE) {
            oldest.next();
            oldest.remove();
        }
        return added;
    }

    public boolean clearGone(TbId npc) {
        return gone.remove(npc);
    }

    public boolean confirmLiving() {
        boolean changed = false;
        for (Map.Entry<String, Body> entry : bodies.entrySet()) {
            Body body = entry.getValue();
            if (!body.isDead() && !body.confirmed()) {
                entry.setValue(body.alive(body.life(), true));
                changed = true;
            }
        }
        return changed;
    }

    private void trimLiving() {
        List<String> living = new ArrayList<>();
        bodies.forEach((entity, body) -> {
            if (!body.isDead()) {
                living.add(entity);
            }
        });
        for (int i = 0; i < living.size() - MAX_LIVING; i++) {
            bodies.remove(living.get(i));
        }
    }

    public static RespawnMemory decode(JsonObject json) {
        RespawnMemory memory = new RespawnMemory();
        JsonElement schema = json.get("schema");
        if (schema != null && schema.isJsonPrimitive() && schema.getAsInt() > SCHEMA) {
            throw new IllegalArgumentException("NPC respawn memory schema " + schema.getAsInt() + " is newer than " + SCHEMA);
        }
        if (json.get("bodies") instanceof JsonObject list) {
            list.entrySet().forEach(e -> {
                Body body = e.getValue() instanceof JsonObject obj ? body(obj) : null;
                if (body != null) {
                    memory.bodies.put(e.getKey(), body);
                }
            });
        }
        if (json.get("gone") instanceof JsonArray list) {
            for (JsonElement element : list) {
                TbId npc = element.isJsonPrimitive() ? TbId.tryParse(element.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
                if (npc != null) {
                    memory.markGone(npc);
                }
            }
        }
        memory.trimLiving();
        return memory;
    }

    private static Body body(JsonObject obj) {
        TbId npc = obj.get("npc") instanceof JsonPrimitive text ? TbId.tryParse(text.getAsString(), TbId.DEFAULT_NAMESPACE) : null;
        if (npc == null) {
            return null;
        }
        Dead dead = null;
        if (obj.get("dead") instanceof JsonObject at) {
            PlaceRef.Point place = BehaviorMemory.point(at.get("place"));
            if (place == null || !(at.get("snapshot") instanceof JsonPrimitive snapshot)) {
                return null;
            }
            dead = new Dead(place, BehaviorMemory.point(at.get("spawn")), BehaviorMemory.point(at.get("home")), flag(at, "fell"),
                    number(at, "due", 0), number(at, "died_day", 0), number(at, "due_day", NO_DAY), flag(at, "used_up"), snapshot.getAsString());
        }
        return new Body(npc, (int) number(obj, "life", 0), flag(obj, "confirmed"), dead);
    }

    private static boolean flag(JsonObject obj, String key) {
        return obj.get(key) instanceof JsonPrimitive value && value.getAsBoolean();
    }

    private static long number(JsonObject obj, String key, long fallback) {
        return obj.get(key) instanceof JsonPrimitive value && value.isNumber() ? value.getAsLong() : fallback;
    }

    public static JsonObject encode(RespawnMemory memory) {
        JsonObject json = new JsonObject();
        json.addProperty("schema", SCHEMA);
        JsonObject list = new JsonObject();
        memory.bodies.forEach((entity, body) -> list.add(entity, encode(body)));
        json.add("bodies", list);
        JsonArray gone = new JsonArray();
        memory.gone.forEach(npc -> gone.add(npc.toString()));
        json.add("gone", gone);
        return json;
    }

    private static JsonObject encode(Body body) {
        JsonObject obj = new JsonObject();
        obj.addProperty("npc", body.npc().toString());
        obj.addProperty("life", body.life());
        obj.addProperty("confirmed", body.confirmed());
        if (body.isDead()) {
            Dead dead = body.dead();
            JsonObject at = new JsonObject();
            at.add("place", BehaviorMemory.point(dead.place(), false));
            if (dead.spawnHome() != null) {
                at.add("spawn", BehaviorMemory.point(dead.spawnHome(), false));
            }
            if (dead.customHome() != null) {
                at.add("home", BehaviorMemory.point(dead.customHome(), true));
            }
            at.addProperty("fell", dead.fell());
            at.addProperty("due", dead.dueTick());
            at.addProperty("died_day", dead.diedDay());
            at.addProperty("due_day", dead.dueDay());
            at.addProperty("used_up", dead.usedUp());
            at.addProperty("snapshot", dead.snapshot());
            obj.add("dead", at);
        }
        return obj;
    }
}
