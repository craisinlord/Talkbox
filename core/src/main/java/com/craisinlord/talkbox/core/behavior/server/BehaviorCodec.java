package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.DirectiveHook;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

public final class BehaviorCodec {
    private static final String KIND = "k";
    private static final String WALK = "walk";
    private static final String FOLLOW = "follow";
    private static final String LEAD = "lead";
    private static final String ALLY = "ally";
    private static final String CROSS = "x";
    private static final String TYPE = "t";
    private static final String RADIUS = "r";
    private static final String SPEED = "s";
    private static final String POSE = "p";
    private static final String ACTIVITY = "a";
    private static final String AT = "at";
    private static final String UNTIL = "u";
    private static final String BLOCK_CHANGE = "b";
    private static final String BLOCK = "block";
    private static final String TO = "to";
    private static final String THEN = "then";
    private static final String PLAYER = "player";
    private static final String EVENT = "event";
    private static final String HOME = "home";
    private static final String DISTANCE = "d";
    private static final String TELEPORT = "tp";
    private static final String POINTS = "pts";
    private static final String WAYPOINT = "wp";
    private static final String WAIT = "w";
    private static final String RESUME = "re";
    private static final String ARRIVE = "ar";
    private static final String GIVE_UP = "give_up";
    private static final String ON_ARRIVE = "on_arrive";
    private static final String ON_GIVE_UP = "on_give_up";
    private static final String RAW = "raw";
    private static final String NAMESPACE = "ns";

    private BehaviorCodec() {}

    public static JsonObject encodeOverride(IdleOverride override) {
        JsonObject json = new JsonObject();
        json.add(ACTIVITY, encodeActivity(override.activity()));
        json.add(AT, BehaviorMemory.point(override.at(), false));
        json.addProperty(UNTIL, override.until());
        json.addProperty(BLOCK_CHANGE, override.untilBlockChange());
        if (override.blockId() != null) {
            json.addProperty(BLOCK, override.blockId());
        }
        return json;
    }

    public static Optional<IdleOverride> decodeOverride(JsonObject json, BehaviorPlan plan) {
        if (json == null) {
            return Optional.empty();
        }
        PlaceRef.Point at = BehaviorMemory.point(json.get(AT));
        JsonElement activity = json.get(ACTIVITY);
        if (at == null || activity == null || !activity.isJsonObject()) {
            return Optional.empty();
        }
        return Optional.of(new IdleOverride(decodeActivity(activity.getAsJsonObject(), plan), at, longOf(json, UNTIL),
                boolOf(json, BLOCK_CHANGE), stringOf(json, BLOCK)));
    }

    public static JsonObject encodeActivity(Activity activity) {
        JsonObject json = new JsonObject();
        json.addProperty(TYPE, activity.name());
        if (activity instanceof Activity.Wander wander) {
            json.addProperty(RADIUS, wander.radius());
            json.addProperty(SPEED, wander.speed());
        } else if (activity instanceof Activity.Stand stand && stand.pose() != null) {
            json.addProperty(POSE, stand.pose());
        }
        return json;
    }

    public static Activity decodeActivity(JsonObject json, BehaviorPlan plan) {
        String type = stringOf(json, TYPE);
        if (Activity.WANDER.equals(type)) {
            return new Activity.Wander(doubleOf(json, RADIUS, 0), doubleOf(json, SPEED, BehaviorPlan.DEFAULT_WANDER_SPEED));
        }
        if (Activity.PATROL.equals(type)) {
            return plan.patrol() != null ? new Activity.Patrol(plan.patrol()) : Activity.STANDING;
        }
        if (Activity.SIT.equals(type)) {
            return new Activity.Sit();
        }
        if (Activity.SLEEP.equals(type)) {
            return new Activity.Sleep();
        }
        if (Activity.VANILLA.equals(type)) {
            return new Activity.Vanilla();
        }
        return new Activity.Stand(stringOf(json, POSE));
    }

    public static JsonObject encodeDirective(Directive directive) {
        JsonObject json = new JsonObject();
        if (directive instanceof Directive.WalkTo walk) {
            json.addProperty(KIND, WALK);
            json.add(TO, BehaviorMemory.vec(walk.target()));
            json.addProperty(SPEED, walk.speed());
            json.addProperty(THEN, walk.then().serializedName());
            if (walk.player() != null) {
                json.addProperty(PLAYER, walk.player().toString());
            }
            if (walk.awaitEvent() != null) {
                json.addProperty(EVENT, walk.awaitEvent().toString());
            }
            json.addProperty(HOME, walk.home());
        } else if (directive instanceof Directive.Follow follow) {
            json.addProperty(KIND, FOLLOW);
            json.addProperty(PLAYER, follow.player().toString());
            json.addProperty(DISTANCE, follow.distance());
            json.addProperty(SPEED, follow.speed());
            json.addProperty(TELEPORT, follow.teleportDistance());
            json.addProperty(UNTIL, follow.untilTick());
        } else if (directive instanceof Directive.Ally ally) {
            json.addProperty(KIND, ALLY);
            json.addProperty(PLAYER, ally.player().toString());
            json.addProperty(DISTANCE, ally.distance());
            json.addProperty(SPEED, ally.speed());
            json.addProperty(TELEPORT, ally.teleportDistance());
            json.addProperty(UNTIL, ally.untilTick());
            json.addProperty(CROSS, ally.crossDimensions());
        } else if (directive instanceof Directive.Lead lead) {
            json.addProperty(KIND, LEAD);
            json.addProperty(PLAYER, lead.player().toString());
            JsonArray points = new JsonArray();
            lead.waypoints().forEach(point -> points.add(BehaviorMemory.vec(point)));
            json.add(POINTS, points);
            json.addProperty(SPEED, lead.speed());
            json.addProperty(WAIT, lead.waitDistance());
            json.addProperty(RESUME, lead.resumeDistance());
            json.addProperty(ARRIVE, lead.arriveDistance());
            json.addProperty(GIVE_UP, lead.giveUpTick());
            json.addProperty(THEN, lead.then().serializedName());
            if (!lead.onArrive().isEmpty()) {
                json.add(ON_ARRIVE, encodeHook(lead.onArrive()));
            }
            if (!lead.onGiveUp().isEmpty()) {
                json.add(ON_GIVE_UP, encodeHook(lead.onGiveUp()));
            }
        }
        return json;
    }

    public static JsonObject encodeDirective(Directive directive, int waypoint) {
        JsonObject json = encodeDirective(directive);
        if (directive instanceof Directive.Lead && waypoint > 0) {
            json.addProperty(WAYPOINT, waypoint);
        }
        return json;
    }

    public static int decodeWaypoint(JsonObject json) {
        return json == null ? 0 : (int) Math.max(0, Math.min(Integer.MAX_VALUE, longOf(json, WAYPOINT)));
    }

    public static Optional<Directive> decodeDirective(JsonObject json, LogicReader logic, Consumer<String> warnings) {
        if (json == null) {
            return Optional.empty();
        }
        try {
            String kind = stringOf(json, KIND);
            if (WALK.equals(kind)) {
                Vec3 to = BehaviorMemory.vec(json.get(TO));
                if (to == null) {
                    return Optional.empty();
                }
                String event = stringOf(json, EVENT);
                return Optional.of(new Directive.WalkTo(to, doubleOf(json, SPEED, BehaviorPlan.DEFAULT_SPEED), then(json), uuidOf(json),
                        event == null ? null : TbId.tryParse(event, TbId.DEFAULT_NAMESPACE), boolOf(json, HOME)));
            }
            if (FOLLOW.equals(kind)) {
                UUID player = uuidOf(json);
                if (player == null) {
                    return Optional.empty();
                }
                return Optional.of(new Directive.Follow(player, doubleOf(json, DISTANCE, 3), doubleOf(json, SPEED, 1), doubleOf(json, TELEPORT, 24),
                        longOf(json, UNTIL)));
            }
            if (ALLY.equals(kind)) {
                UUID player = uuidOf(json);
                if (player == null) {
                    return Optional.empty();
                }
                return Optional.of(new Directive.Ally(player, doubleOf(json, DISTANCE, 4), doubleOf(json, SPEED, 1.1), doubleOf(json, TELEPORT, 32),
                        longOf(json, UNTIL), boolOf(json, CROSS)));
            }
            if (LEAD.equals(kind)) {
                UUID player = uuidOf(json);
                JsonElement points = json.get(POINTS);
                if (player == null || points == null || !points.isJsonArray()) {
                    return Optional.empty();
                }
                List<Vec3> waypoints = new ArrayList<>();
                for (JsonElement point : points.getAsJsonArray()) {
                    Vec3 vec = BehaviorMemory.vec(point);
                    if (vec != null) {
                        waypoints.add(vec);
                    }
                }
                if (waypoints.isEmpty()) {
                    return Optional.empty();
                }
                return Optional.of(new Directive.Lead(player, waypoints, doubleOf(json, SPEED, 0.9), doubleOf(json, WAIT, 8), doubleOf(json, RESUME, 4),
                        doubleOf(json, ARRIVE, 3), longOf(json, GIVE_UP), decodeHook(json.get(ON_ARRIVE), ON_ARRIVE, logic, warnings),
                        decodeHook(json.get(ON_GIVE_UP), ON_GIVE_UP, logic, warnings), then(json)));
            }
        } catch (RuntimeException e) {
            warnings.accept("Talkbox dropped a stored NPC directive: " + e.getMessage());
        }
        return Optional.empty();
    }

    private static JsonObject encodeHook(DirectiveHook hook) {
        JsonObject json = new JsonObject();
        json.add(RAW, hook.raw().deepCopy());
        json.addProperty(NAMESPACE, hook.namespace());
        return json;
    }

    private static DirectiveHook decodeHook(JsonElement json, String name, LogicReader logic, Consumer<String> warnings) {
        if (json == null || !json.isJsonObject()) {
            return DirectiveHook.NONE;
        }
        JsonObject obj = json.getAsJsonObject();
        JsonElement raw = obj.get(RAW);
        String namespace = stringOf(obj, NAMESPACE);
        if (raw == null || !raw.isJsonObject()) {
            return DirectiveHook.NONE;
        }
        ContentProblems problems = new ContentProblems();
        ParseContext ctx = new ParseContext(TbId.of(namespace == null || !TbId.isValidNamespace(namespace) ? TbId.DEFAULT_NAMESPACE : namespace,
                "npc_behavior"), name, problems);
        try {
            DirectiveHook hook = DirectiveHook.parse(raw, ctx, logic);
            if (problems.hasErrors()) {
                warnings.accept("Talkbox dropped the stored " + name + " block of an NPC directive: " + problems.all());
                return DirectiveHook.NONE;
            }
            return hook;
        } catch (ContentException | RuntimeException e) {
            warnings.accept("Talkbox dropped the stored " + name + " block of an NPC directive: " + e.getMessage());
            return DirectiveHook.NONE;
        }
    }

    private static Then then(JsonObject json) {
        Then then = Then.byName(stringOf(json, THEN));
        return then == null ? Then.STAY : then;
    }

    private static UUID uuidOf(JsonObject json) {
        String text = stringOf(json, PLAYER);
        if (text == null) {
            return null;
        }
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String stringOf(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }

    private static long longOf(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsLong() : 0L;
    }

    private static double doubleOf(JsonObject json, String key, double fallback) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber() ? value.getAsDouble() : fallback;
    }

    private static boolean boolOf(JsonObject json, String key) {
        JsonElement value = json.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
    }
}
