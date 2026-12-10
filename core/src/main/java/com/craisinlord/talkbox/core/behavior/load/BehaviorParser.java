package com.craisinlord.talkbox.core.behavior.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.DayTime;
import com.craisinlord.talkbox.core.behavior.HomeSpec;
import com.craisinlord.talkbox.core.behavior.PatrolSpec;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ScheduleBlock;
import com.craisinlord.talkbox.core.behavior.TimeWindow;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.parse.ContentFields;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.ship.VoyageParser;
import com.craisinlord.talkbox.core.ship.VoyageSpec;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BehaviorParser {
    public static final List<String> KEYS = List.of("wander_speed", "speed", "home", "home_radius", "places", "idle_at", "patrol",
            "sleep_at_night", "schedule", "voyage");
    public static final int TICKS_PER_SECOND = 20;
    public static final int DEFAULT_SLEEP_FROM = 12_500;
    public static final int DEFAULT_SLEEP_TO = 23_500;
    public static final String BED = "bed";

    private static final String[] BLOCK_FIELDS = {
        "id", "from", "to", "period", "at", "idle", "wander_radius", "patrol", "pose", "if", "priority", "days"
    };

    private final LogicReader logic;

    public BehaviorParser(LogicReader logic) {
        this.logic = logic;
    }

    public BehaviorPlan parse(JsonObject obj, NpcDefinition.Behavior legacy, ParseContext ctx) throws ContentException {
        boolean idleExplicit = JsonFields.has(obj, "idle");
        String idleName = idleName(legacy.idle(), idleExplicit, ctx.at("idle"));
        double speed = speed(obj, "speed", BehaviorPlan.DEFAULT_SPEED, ctx);
        double wanderSpeed = speed(obj, "wander_speed", BehaviorPlan.DEFAULT_WANDER_SPEED, ctx);
        Map<String, PlaceRef> places = places(obj, ctx);
        PatrolSpec patrol = JsonFields.has(obj, "patrol") ? patrol(obj.get("patrol"), ctx.at("patrol")) : null;
        Activity idle = activity(idleName, legacy.wanderRadius(), wanderSpeed, patrol, null, ctx.at("idle"));
        HomeSpec home = JsonFields.has(obj, "home") ? home(obj.get("home"), ctx.at("home")) : HomeSpec.AT_SPAWN;
        double homeRadius = 0;
        if (JsonFields.has(obj, "home_radius")) {
            homeRadius = JsonFields.optDouble(obj, "home_radius", 0, ctx);
            if (homeRadius <= 0) {
                throw ctx.at("home_radius").fail("Must be greater than 0");
            }
        }
        PlaceRef idleAt = JsonFields.has(obj, "idle_at") ? PlaceParser.parseStored(obj.get("idle_at"), ctx.at("idle_at")) : PlaceRef.HOME;
        List<ScheduleBlock> schedule = new ArrayList<>();
        if (JsonFields.has(obj, "schedule")) {
            JsonArray array = JsonFields.array(obj.get("schedule"), ctx.at("schedule"));
            for (int i = 0; i < array.size(); i++) {
                schedule.add(block(array.get(i), i, idleName, legacy.wanderRadius(), wanderSpeed, patrol, ctx.at("schedule").at(i)));
            }
        }
        boolean sleepAtNight = false;
        if (JsonFields.has(obj, "sleep_at_night")) {
            ScheduleBlock sleep = sleepAtNight(obj.get("sleep_at_night"), places, ctx.at("sleep_at_night"));
            if (sleep != null) {
                schedule.add(sleep);
                sleepAtNight = true;
            }
        }
        VoyageSpec voyage = JsonFields.has(obj, "voyage") ? VoyageParser.parse(obj.get("voyage"), ctx.at("voyage")) : null;
        return new BehaviorPlan(idle, idleExplicit, home, homeRadius, places, idleAt, patrol, schedule, speed, wanderSpeed, sleepAtNight, voyage);
    }

    public static Activity activity(String name, double radius, double wanderSpeed, PatrolSpec patrol, String pose, ParseContext ctx) {
        switch (name) {
            case Activity.WANDER:
                return new Activity.Wander(radius, wanderSpeed);
            case Activity.PATROL:
                if (patrol == null) {
                    ctx.error("\"patrol\" idle needs a \"patrol\" block with at least 2 points; using stand");
                    return new Activity.Stand(pose);
                }
                return new Activity.Patrol(patrol);
            case Activity.SIT:
                return new Activity.Sit();
            case Activity.SLEEP:
                return new Activity.Sleep();
            case Activity.VANILLA:
                return new Activity.Vanilla();
            default:
                return new Activity.Stand(pose);
        }
    }

    public static double speed(JsonObject obj, String key, double fallback, ParseContext ctx) throws ContentException {
        double value = JsonFields.optDouble(obj, key, fallback, ctx);
        if (!(value > 0) || value > BehaviorPlan.MAX_SPEED) {
            throw ctx.at(key).fail("Speed must be greater than 0 and at most " + BehaviorPlan.MAX_SPEED + " but found " + value);
        }
        return value;
    }

    public static int seconds(JsonObject obj, String key, int fallbackSeconds, ParseContext ctx) throws ContentException {
        double value = JsonFields.optDouble(obj, key, fallbackSeconds, ctx);
        if (value < 0 || !Double.isFinite(value)) {
            throw ctx.at(key).fail("Must be 0 or more seconds");
        }
        return (int) Math.round(value * TICKS_PER_SECOND);
    }

    public static double distance(JsonObject obj, String key, double fallback, ParseContext ctx) throws ContentException {
        double value = JsonFields.optDouble(obj, key, fallback, ctx);
        if (!(value > 0) || !Double.isFinite(value)) {
            throw ctx.at(key).fail("Must be greater than 0");
        }
        return value;
    }

    public static String idleName(String raw, boolean explicit, ParseContext ctx) {
        if (raw == null) {
            return Activity.STAND;
        }
        if (!Activity.isKnown(raw)) {
            if (explicit) {
                ctx.warn("Unknown idle '" + raw + "'; expected one of " + String.join(", ", Activity.NAMES) + ". Using stand");
            }
            return Activity.STAND;
        }
        return raw;
    }

    private static Map<String, PlaceRef> places(JsonObject obj, ParseContext ctx) throws ContentException {
        Map<String, PlaceRef> places = new LinkedHashMap<>();
        JsonObject json = JsonFields.optObject(obj, "places", ctx);
        if (json == null) {
            return places;
        }
        ParseContext at = ctx.at("places");
        for (Map.Entry<String, JsonElement> entry : json.entrySet()) {
            String name = entry.getKey();
            if (PlaceRef.isReserved(name)) {
                throw at.at(name).fail("\"" + name + "\" is a reserved place name");
            }
            PlaceParser.placeName(name, at.at(name));
            places.put(name, PlaceParser.parseStored(entry.getValue(), at.at(name)));
        }
        return places;
    }

    public static PatrolSpec patrol(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("points", "mode", "pause", "speed"));
        JsonArray array = JsonFields.array(JsonFields.require(obj, "points", ctx), ctx.at("points"));
        if (array.size() < 2) {
            throw ctx.at("points").fail("A patrol needs at least 2 points");
        }
        List<PlaceRef> points = new ArrayList<>();
        for (int i = 0; i < array.size(); i++) {
            points.add(PlaceParser.parseStored(array.get(i), ctx.at("points").at(i)));
        }
        String modeName = JsonFields.optToken(obj, "mode", PatrolSpec.Mode.LOOP.serializedName(), ctx);
        PatrolSpec.Mode mode = PatrolSpec.Mode.byName(modeName);
        if (mode == null) {
            throw ctx.at("mode").fail("Unknown patrol mode '" + modeName + "'; expected loop or ping_pong");
        }
        int pauseMin = 0;
        int pauseMax = 0;
        if (JsonFields.has(obj, "pause")) {
            JsonElement pause = obj.get("pause");
            ParseContext pauseCtx = ctx.at("pause");
            if (pause.isJsonArray()) {
                JsonArray range = pause.getAsJsonArray();
                if (range.size() != 2) {
                    throw pauseCtx.fail("Expected seconds or [min, max]");
                }
                pauseMin = pauseTicks(JsonFields.asNumber(range.get(0), pauseCtx.at(0)), pauseCtx.at(0));
                pauseMax = pauseTicks(JsonFields.asNumber(range.get(1), pauseCtx.at(1)), pauseCtx.at(1));
                if (pauseMax < pauseMin) {
                    throw pauseCtx.fail("The maximum pause is smaller than the minimum");
                }
            } else {
                pauseMin = pauseTicks(JsonFields.asNumber(pause, pauseCtx), pauseCtx);
                pauseMax = pauseMin;
            }
        }
        double speed = speed(obj, "speed", PatrolSpec.DEFAULT_SPEED, ctx);
        return new PatrolSpec(points, mode, pauseMin, pauseMax, speed);
    }

    private static int pauseTicks(double seconds, ParseContext ctx) throws ContentException {
        if (seconds < 0 || !Double.isFinite(seconds)) {
            throw ctx.fail("A pause must be 0 or more seconds");
        }
        return (int) Math.round(seconds * TICKS_PER_SECOND);
    }

    private static HomeSpec home(JsonElement json, ParseContext ctx) throws ContentException {
        if (JsonFields.isString(json)) {
            String text = JsonFields.asToken(json, ctx);
            if (!HomeSpec.SPAWN.equals(text)) {
                throw ctx.fail("Expected \"spawn\", [x, y, z] or {\"pos\": [x, y, z], \"dimension\": ...} but found '" + text + "'");
            }
            return HomeSpec.AT_SPAWN;
        }
        PlaceRef place = PlaceParser.parse(json, ctx);
        if (!(place instanceof PlaceRef.Point point)) {
            throw ctx.fail("\"home\" must be \"spawn\" or coordinates");
        }
        return new HomeSpec(point);
    }

    private ScheduleBlock block(JsonElement json, int index, String npcIdle, double npcRadius, double wanderSpeed, PatrolSpec npcPatrol,
            ParseContext ctx) throws ContentException {
        ContentFields fields = ContentFields.of(json, ctx, BLOCK_FIELDS);
        String id = Keys.keyOrIndex(fields, "id", index);
        TimeWindow window = window(fields.json(), ctx);
        Set<Integer> days = days(fields.json(), ctx);
        PlaceRef at = fields.has("at") ? PlaceParser.parseStored(fields.get("at"), fields.at("at")) : PlaceRef.HOME;
        String idle = fields.has("idle") ? idleName(fields.requireString("idle"), true, fields.at("idle")) : npcIdle;
        double radius = npcRadius;
        if (fields.has("wander_radius")) {
            radius = fields.optDouble("wander_radius", npcRadius);
            if (radius < 0) {
                throw fields.at("wander_radius").fail("Must be 0 or more");
            }
        }
        PatrolSpec patrol = fields.has("patrol") ? patrol(fields.get("patrol"), fields.at("patrol")) : npcPatrol;
        String pose = fields.optString("pose");
        if (pose != null && !Activity.STAND.equals(idle)) {
            fields.at("pose").warn("\"pose\" only applies to the stand idle");
        }
        Activity activity = activity(idle, radius, wanderSpeed, patrol, pose, fields.has("idle") ? fields.at("idle") : ctx);
        Condition when = fields.has("if") ? fields.condition("if", logic) : Condition.ALWAYS;
        int priority = fields.optInt("priority", 0);
        fields.finish();
        return new ScheduleBlock(id, window, days, at, activity, when, priority, false);
    }

    private static TimeWindow window(JsonObject obj, ParseContext ctx) throws ContentException {
        boolean hasRange = JsonFields.has(obj, "from") || JsonFields.has(obj, "to");
        if (JsonFields.has(obj, "period")) {
            if (hasRange) {
                throw ctx.fail("Use either \"period\" or \"from\"/\"to\", not both");
            }
            String name = JsonFields.requireToken(obj, "period", ctx);
            TimeCondition.Period period = TimeCondition.Period.byName(name);
            if (period == null) {
                throw ctx.at("period").fail("Unknown period '" + name + "'; expected dawn, day, dusk or night");
            }
            return TimeWindow.of(period);
        }
        if (!hasRange) {
            throw ctx.fail("A schedule block needs \"from\" and \"to\", or a \"period\"");
        }
        int from = time(JsonFields.require(obj, "from", ctx), ctx.at("from"));
        int to = time(JsonFields.require(obj, "to", ctx), ctx.at("to"));
        if (from == to) {
            throw ctx.fail("\"from\" and \"to\" must differ");
        }
        return new TimeWindow(from, to, null);
    }

    public static int time(JsonElement json, ParseContext ctx) throws ContentException {
        try {
            if (JsonFields.isString(json)) {
                return DayTime.parseClock(json.getAsString());
            }
            return DayTime.fromTicks(JsonFields.asLong(json, ctx));
        } catch (IllegalArgumentException e) {
            throw ctx.fail(e.getMessage());
        }
    }

    private static Set<Integer> days(JsonObject obj, ParseContext ctx) throws ContentException {
        Set<Integer> days = new LinkedHashSet<>();
        JsonArray array = JsonFields.optArray(obj, "days", ctx);
        if (array == null) {
            return days;
        }
        if (array.isEmpty()) {
            throw ctx.at("days").fail("Expected at least one day (0 to 6)");
        }
        for (int i = 0; i < array.size(); i++) {
            days.add(JsonFields.asInt(array.get(i), 0, DayTime.DAYS_PER_WEEK - 1, ctx.at("days").at(i)));
        }
        return days;
    }

    private static ScheduleBlock sleepAtNight(JsonElement json, Map<String, PlaceRef> places, ParseContext ctx) throws ContentException {
        PlaceRef defaultAt = places.containsKey(BED) ? new PlaceRef.Named(BED) : PlaceRef.HOME;
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isBoolean()) {
            if (!json.getAsBoolean()) {
                return null;
            }
            return sleepBlock(DEFAULT_SLEEP_FROM, DEFAULT_SLEEP_TO, defaultAt);
        }
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("at", "from", "to"));
        PlaceRef at = JsonFields.has(obj, "at") ? PlaceParser.parseStored(obj.get("at"), ctx.at("at")) : defaultAt;
        int from = JsonFields.has(obj, "from") ? time(obj.get("from"), ctx.at("from")) : DEFAULT_SLEEP_FROM;
        int to = JsonFields.has(obj, "to") ? time(obj.get("to"), ctx.at("to")) : DEFAULT_SLEEP_TO;
        if (from == to) {
            throw ctx.fail("\"from\" and \"to\" must differ");
        }
        return sleepBlock(from, to, at);
    }

    private static ScheduleBlock sleepBlock(int from, int to, PlaceRef at) {
        return new ScheduleBlock(ScheduleBlock.SLEEP_ID, new TimeWindow(from, to, null), Set.of(), at, new Activity.Sleep(), Condition.ALWAYS,
                ScheduleBlock.SLEEP_PRIORITY, true);
    }
}
