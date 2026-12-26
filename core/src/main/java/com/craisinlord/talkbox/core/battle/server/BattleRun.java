package com.craisinlord.talkbox.core.battle.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.combat.AllyState;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public final class BattleRun {
    public static final String TAG_PREFIX = "talkbox.battle.";

    public record Pending(BattleDefinition.AllyKind kind, TbId id, CombatRole role, boolean enemy, double spread) {
        public Pending {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(id, "id");
        }
    }

    public static final class Spawned {
        private final String entity;
        private final Pending origin;
        private AllyState last = AllyState.ALIVE;

        public Spawned(String entity, Pending origin) {
            this.entity = Objects.requireNonNull(entity, "entity");
            this.origin = Objects.requireNonNull(origin, "origin");
        }

        public String entity() {
            return entity;
        }

        public Pending origin() {
            return origin;
        }

        public AllyState last() {
            return last;
        }

        void last(AllyState state) {
            last = state;
        }

        boolean savedWithChunk() {
            return origin.kind() == BattleDefinition.AllyKind.ENTITY;
        }

        public boolean standIn() {
            return !origin.enemy() && origin.kind() != BattleDefinition.AllyKind.ENTITY;
        }
    }

    private final UUID id;
    private final TbId battle;
    private final UUID player;
    private final long startedAt;
    private final Deque<Pending> pending = new ArrayDeque<>();
    private final List<Spawned> spawned = new ArrayList<>();
    private final Set<String> lost = new LinkedHashSet<>();
    private TbId dimension;
    private Vec3 anchor;
    private long anchoredAt = -1;
    private long nextArrivalAt;
    private boolean bossSeen;
    private boolean bossDied;
    private long bossMissingSince = -1;
    private boolean bossScaled;
    private String bossPhase;
    private String bossEntity;
    private long offlineSince = -1;
    private boolean leaderPresent;
    private boolean leaderStrayed;
    private long searchUntil;
    private boolean resumed;

    public BattleRun(UUID id, TbId battle, UUID player, long startedAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.battle = Objects.requireNonNull(battle, "battle");
        this.player = Objects.requireNonNull(player, "player");
        this.startedAt = startedAt;
    }

    public UUID id() {
        return id;
    }

    public TbId battle() {
        return battle;
    }

    public UUID player() {
        return player;
    }

    public long startedAt() {
        return startedAt;
    }

    Set<String> lost() {
        return lost;
    }

    public String tag() {
        return tag(id);
    }

    static String tag(UUID id) {
        return TAG_PREFIX + id.toString().substring(0, 8).toLowerCase(Locale.ROOT);
    }

    public Deque<Pending> pending() {
        return pending;
    }

    public List<Spawned> spawned() {
        return spawned;
    }

    public TbId dimension() {
        return dimension;
    }

    public Vec3 anchor() {
        return anchor;
    }

    public boolean anchored() {
        return anchoredAt >= 0;
    }

    public long anchoredAt() {
        return anchoredAt;
    }

    void anchor(TbId dimension, Vec3 anchor, long now) {
        this.dimension = dimension;
        this.anchor = anchor;
        this.anchoredAt = now;
        this.nextArrivalAt = now;
    }

    long nextArrivalAt() {
        return nextArrivalAt;
    }

    void nextArrivalAt(long tick) {
        nextArrivalAt = tick;
    }

    boolean bossSeen() {
        return bossSeen;
    }

    void bossSeen(boolean seen) {
        bossSeen = seen;
    }

    boolean bossDied() {
        return bossDied;
    }

    void bossDied(boolean died) {
        bossDied = died;
    }

    long bossMissingSince() {
        return bossMissingSince;
    }

    void bossMissingSince(long tick) {
        bossMissingSince = tick;
    }

    boolean bossScaled() {
        return bossScaled;
    }

    void bossScaled(boolean scaled) {
        bossScaled = scaled;
    }

    String bossEntity() {
        return bossEntity;
    }

    void bossEntity(String entity) {
        bossEntity = entity;
    }

    String bossPhase() {
        return bossPhase;
    }

    void bossPhase(String phase) {
        bossPhase = phase;
    }

    long offlineSince() {
        return offlineSince;
    }

    void offlineSince(long tick) {
        offlineSince = tick;
    }

    boolean leaderPresent() {
        return leaderPresent;
    }

    void leaderPresent(boolean present) {
        leaderPresent = present;
    }

    boolean leaderStrayed() {
        return leaderStrayed;
    }

    void leaderStrayed(boolean strayed) {
        leaderStrayed = strayed;
    }

    long searchUntil() {
        return searchUntil;
    }

    void searchUntil(long tick) {
        searchUntil = tick;
    }

    boolean resumed() {
        return resumed;
    }

    void resumed(boolean value) {
        resumed = value;
    }

    public int allyCount() {
        int count = 0;
        for (Pending each : pending) {
            count += each.enemy() ? 0 : 1;
        }
        for (Spawned each : spawned) {
            count += each.origin().enemy() ? 0 : 1;
        }
        return count;
    }

    public boolean hasEnemiesLeft() {
        for (Pending each : pending) {
            if (each.enemy()) {
                return true;
            }
        }
        for (Spawned each : spawned) {
            if (each.origin().enemy()) {
                return true;
            }
        }
        return false;
    }

    public JsonObject encode() {
        JsonObject json = new JsonObject();
        json.addProperty("id", id.toString());
        json.addProperty("battle", battle.toString());
        json.addProperty("player", player.toString());
        json.addProperty("started", startedAt);
        if (anchored()) {
            json.addProperty("dimension", dimension == null ? "" : dimension.toString());
            JsonArray at = new JsonArray();
            at.add(anchor.x());
            at.add(anchor.y());
            at.add(anchor.z());
            json.add("anchor", at);
            json.addProperty("anchored", anchoredAt);
        }
        json.addProperty("boss_seen", bossSeen);
        json.addProperty("boss_scaled", bossScaled);
        JsonArray queue = new JsonArray();
        pending.forEach(each -> queue.add(encode(each)));
        json.add("pending", queue);
        JsonArray alive = new JsonArray();
        for (Spawned each : spawned) {
            JsonObject obj = encode(each.origin());
            obj.addProperty("entity", each.entity());
            obj.addProperty("state", each.last().name());
            alive.add(obj);
        }
        json.add("spawned", alive);
        if (!lost.isEmpty()) {
            JsonArray missing = new JsonArray();
            lost.forEach(missing::add);
            json.add("lost", missing);
        }
        return json;
    }

    private static JsonObject encode(Pending pending) {
        JsonObject obj = new JsonObject();
        obj.addProperty("kind", pending.kind().name());
        obj.addProperty("id", pending.id().toString());
        if (pending.role() != null) {
            obj.addProperty("role", pending.role().serializedName());
        }
        obj.addProperty("enemy", pending.enemy());
        obj.addProperty("spread", pending.spread());
        return obj;
    }

    public static BattleRun decode(JsonObject json) {
        UUID id = UUID.fromString(json.get("id").getAsString());
        TbId battle = TbId.parse(json.get("battle").getAsString());
        UUID player = UUID.fromString(json.get("player").getAsString());
        BattleRun run = new BattleRun(id, battle, player, json.has("started") ? json.get("started").getAsLong() : 0);
        if (json.has("anchor") && json.get("anchor").isJsonArray()) {
            JsonArray at = json.getAsJsonArray("anchor");
            String dimension = json.has("dimension") ? json.get("dimension").getAsString() : "";
            run.anchor(dimension.isEmpty() ? null : TbId.tryParse(dimension, "minecraft"),
                    new Vec3(at.get(0).getAsDouble(), at.get(1).getAsDouble(), at.get(2).getAsDouble()),
                    json.has("anchored") ? json.get("anchored").getAsLong() : 0);
        }
        run.bossSeen = json.has("boss_seen") && json.get("boss_seen").getAsBoolean();
        run.bossScaled = json.has("boss_scaled") && json.get("boss_scaled").getAsBoolean();
        if (json.has("pending")) {
            for (JsonElement each : json.getAsJsonArray("pending")) {
                run.pending.add(decodePending(each.getAsJsonObject()));
            }
        }
        if (json.has("spawned")) {
            for (JsonElement each : json.getAsJsonArray("spawned")) {
                JsonObject obj = each.getAsJsonObject();
                Spawned spawned = new Spawned(obj.get("entity").getAsString(), decodePending(obj));
                if (obj.has("state")) {
                    spawned.last(AllyState.valueOf(obj.get("state").getAsString()));
                }
                run.spawned.add(spawned);
            }
        }
        if (json.has("lost")) {
            for (JsonElement each : json.getAsJsonArray("lost")) {
                run.lost.add(each.getAsString());
            }
        }
        run.resumed = true;
        return run;
    }

    private static Pending decodePending(JsonObject obj) {
        CombatRole role = obj.has("role") ? CombatRole.byName(obj.get("role").getAsString()) : null;
        return new Pending(BattleDefinition.AllyKind.valueOf(obj.get("kind").getAsString()), TbId.parse(obj.get("id").getAsString()), role,
                obj.has("enemy") && obj.get("enemy").getAsBoolean(), obj.has("spread") ? obj.get("spread").getAsDouble() : 0);
    }
}
