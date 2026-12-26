package com.craisinlord.talkbox.core.construct.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.construct.BuildCrew;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.construct.BuildStep;
import com.craisinlord.talkbox.core.construct.Resident;
import com.craisinlord.talkbox.core.logic.builtin.LogicJson;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class BuildJson {
    private static final String MINECRAFT = "minecraft";
    private static final int MAX_COUNT = 100_000;

    private BuildJson() {}

    static BuildSite site(JsonObject obj, ParseContext ctx) throws ContentException {
        boolean piece = JsonFields.has(obj, "piece");
        boolean find = JsonFields.has(obj, "find");
        if ((piece ? 1 : 0) + (find ? 1 : 0) + (JsonFields.has(obj, "at") ? 1 : 0) != 1) {
            throw ctx.fail("A build needs exactly one of \"piece\", \"find\" and \"at\"");
        }
        if ((piece || find) && (JsonFields.has(obj, "rotation") || JsonFields.has(obj, "dimension"))) {
            throw ctx.fail("\"rotation\" and \"dimension\" only go with \"at\"");
        }
        if (find) {
            return find(obj, ctx);
        }
        if (piece) {
            String selector = JsonFields.requireString(obj, "piece", ctx);
            try {
                PieceMatcher.parse(selector);
            } catch (IllegalArgumentException e) {
                throw ctx.at("piece").fail(e.getMessage());
            }
            return new BuildSite.Piece(selector);
        }
        double[] at = point(obj, ctx);
        int rotation = JsonFields.optInt(obj, "rotation", 0, ctx);
        if (Math.floorMod(rotation, 90) != 0) {
            throw ctx.at("rotation").fail("The rotation must be 0, 90, 180 or 270");
        }
        return new BuildSite.At((int) Math.floor(at[0]), (int) Math.floor(at[1]), (int) Math.floor(at[2]), rotation / 90,
                JsonFields.optId(obj, "dimension", MINECRAFT, ctx));
    }

    private static BuildSite find(JsonObject obj, ParseContext ctx) throws ContentException {
        ParseContext at = ctx.at("find");
        if (JsonFields.has(obj, "replaces")) {
            throw ctx.at("replaces").fail("A build that finds its own place replaces nothing");
        }
        if (obj.get("find").isJsonPrimitive()) {
            if (!JsonFields.optBool(obj, "find", true, ctx)) {
                throw at.fail("Expected true or an object");
            }
            return BuildSite.Find.DEFAULT;
        }
        JsonObject find = JsonFields.object(obj.get("find"), at);
        JsonFields.warnUnknown(find, at, List.of("radius", "slope", "gap", "sink", "front"));
        BuildSite.Side front = null;
        if (JsonFields.has(find, "front")) {
            String name = JsonFields.requireString(find, "front", at);
            for (BuildSite.Side side : BuildSite.Side.values()) {
                if (side.name().equalsIgnoreCase(name)) {
                    front = side;
                }
            }
            if (front == null) {
                throw at.at("front").fail("Expected north, east, south or west: where the front is in the structure file");
            }
        }
        return new BuildSite.Find(within(find, "radius", BuildSite.Find.DEFAULT_RADIUS, BuildSite.Find.MAX_RADIUS, at),
                within(find, "slope", BuildSite.Find.DEFAULT_SLOPE, BuildSite.Find.MAX_SLOPE, at),
                within(find, "gap", BuildSite.Find.DEFAULT_GAP, BuildSite.Find.MAX_GAP, at),
                within(find, "sink", BuildSite.Find.DEFAULT_SINK, BuildSite.Find.MAX_SINK, at), front);
    }

    private static int within(JsonObject obj, String key, int fallback, int max, ParseContext ctx) throws ContentException {
        return JsonFields.has(obj, key) ? JsonFields.asInt(obj.get(key), 0, max, ctx.at(key)) : fallback;
    }

    static VariableRef flag(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "flag")) {
            return null;
        }
        String text = JsonFields.requireString(obj, "flag", ctx);
        try {
            VariableRef ref = VariableRef.parse(text, VariableScope.VILLAGE);
            if (ref.scope() == VariableScope.GLOBAL || ref.scope() == VariableScope.VILLAGE) {
                return ref;
            }
        } catch (IllegalArgumentException e) {
            throw ctx.at("flag").fail(e.getMessage());
        }
        throw ctx.at("flag").fail("A build is shared by everyone, so its flag must be a village or global one, such as village.water");
    }

    static List<BuildStep> steps(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "stages")) {
            List<ItemTake> needs = needs(obj, ctx);
            return needs.isEmpty() ? BuildStep.WHOLE : List.of(new BuildStep(BuildStep.ONLY, 100, needs));
        }
        if (JsonFields.has(obj, "needs")) {
            throw ctx.at("needs").fail("With \"stages\", each stage has its own \"needs\"");
        }
        JsonArray array = JsonFields.array(obj.get("stages"), ctx.at("stages"));
        if (array.isEmpty()) {
            throw ctx.at("stages").fail("Expected at least one stage");
        }
        List<BuildStep> steps = new ArrayList<>();
        Set<String> names = new HashSet<>();
        int before = 0;
        for (int i = 0; i < array.size(); i++) {
            ParseContext at = ctx.at("stages").at(i);
            JsonObject stage = JsonFields.object(array.get(i), at);
            JsonFields.warnUnknown(stage, at, List.of("key", "percent", "needs"));
            String id = JsonFields.requireString(stage, "key", at);
            if (!TbId.isValidPath(id)) {
                throw at.at("key").fail("A stage key may only use a-z, 0-9, _, -, . and /");
            }
            if (!names.add(id)) {
                throw at.at("key").fail("There already is a stage '" + id + "'");
            }
            boolean last = i == array.size() - 1;
            int percent = JsonFields.optInt(stage, "percent", last ? 100 : Math.max(before + 1, (i + 1) * 100 / array.size()), at);
            if (percent <= before || percent > 100) {
                throw at.at("percent").fail("Expected more than " + before + " and at most 100: how much of the building stands after this stage");
            }
            if (last && percent != 100) {
                throw at.at("percent").fail("The last stage finishes the building, so it ends at 100");
            }
            before = percent;
            steps.add(new BuildStep(id, percent, needs(stage, at)));
        }
        return steps;
    }

    private static List<ItemTake> needs(JsonObject obj, ParseContext ctx) throws ContentException {
        List<ItemTake> needs = new ArrayList<>();
        JsonArray array = JsonFields.optArray(obj, "needs", ctx);
        for (int i = 0; array != null && i < array.size(); i++) {
            ParseContext at = ctx.at("needs").at(i);
            JsonObject need = JsonFields.object(array.get(i), at);
            JsonFields.warnUnknown(need, at, List.of("item", "count", "components"));
            int count = JsonFields.has(need, "count") ? JsonFields.asInt(need.get("count"), 1, MAX_COUNT, at.at("count")) : 1;
            needs.add(new ItemTake(LogicJson.requireItem(need, "item", at), count));
        }
        return needs;
    }

    static BuildCrew crew(JsonObject obj, String namespace, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "workers")) {
            return BuildCrew.NONE;
        }
        ParseContext at = ctx.at("workers");
        if (JsonFields.isNumber(obj.get("workers"))) {
            return new BuildCrew(JsonFields.asInt(obj.get("workers"), 0, BuildCrew.MAX_WORKERS, at), List.of(), BuildCrew.DEFAULT_RADIUS);
        }
        JsonObject workers = JsonFields.object(obj.get("workers"), at);
        JsonFields.warnUnknown(workers, at, List.of("count", "npcs", "radius"));
        List<TbId> npcs = JsonFields.has(workers, "npcs") ? LogicJson.requireIds(workers, "npcs", namespace, at) : List.of();
        int count = JsonFields.has(workers, "count") ? JsonFields.asInt(workers.get("count"), 1, BuildCrew.MAX_WORKERS, at.at("count"))
                : npcs.isEmpty() ? 2 : Math.min(npcs.size(), BuildCrew.MAX_WORKERS);
        int radius = JsonFields.has(workers, "radius") ? JsonFields.asInt(workers.get("radius"), 1, BuildCrew.MAX_RADIUS, at.at("radius"))
                : BuildCrew.DEFAULT_RADIUS;
        return new BuildCrew(count, npcs, radius);
    }

    static List<Resident> residents(JsonObject obj, String namespace, ParseContext ctx) throws ContentException {
        List<Resident> residents = new ArrayList<>();
        JsonArray array = JsonFields.optArray(obj, "residents", ctx);
        for (int i = 0; array != null && i < array.size(); i++) {
            ParseContext at = ctx.at("residents").at(i);
            JsonObject resident = JsonFields.object(array.get(i), at);
            JsonFields.warnUnknown(resident, at, List.of("npc", "entity", "profession", "at", "yaw"));
            double[] point = point(resident, at);
            TbId entity = JsonFields.optId(resident, "entity", MINECRAFT, at);
            TbId profession = JsonFields.optId(resident, "profession", MINECRAFT, at);
            if (profession != null && entity != null && !entity.equals(Resident.VILLAGER)) {
                throw at.at("profession").fail("Only a minecraft:villager has a profession");
            }
            residents.add(new Resident(JsonFields.optId(resident, "npc", namespace, at), entity, profession, point[0], point[1], point[2],
                    (float) JsonFields.optDouble(resident, "yaw", 0, at)));
        }
        return residents;
    }

    private static double[] point(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonArray at = JsonFields.array(JsonFields.require(obj, "at", ctx), ctx.at("at"));
        if (at.size() != 3) {
            throw ctx.at("at").fail("Expected [x, y, z]");
        }
        double[] point = new double[3];
        for (int i = 0; i < 3; i++) {
            point[i] = JsonFields.asNumber(at.get(i), ctx.at("at").at(i));
        }
        return point;
    }
}
