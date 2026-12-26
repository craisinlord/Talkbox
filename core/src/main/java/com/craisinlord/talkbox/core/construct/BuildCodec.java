package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;

final class BuildCodec {
    private static final String ID = "id";
    private static final String STRUCTURE = "structure";
    private static final String REPLACES = "replaces";
    private static final String SPEED = "speed";
    private static final String EFFECTS = "effects";
    private static final String ENTITIES = "entities";
    private static final String FLAG = "flag";
    private static final String STEPS = "steps";
    private static final String PERCENT = "percent";
    private static final String NEEDS = "needs";
    private static final String ITEM = "item";
    private static final String TAG = "tag";
    private static final String COMPONENTS = "components";
    private static final String COUNT = "count";
    private static final String CREW = "crew";
    private static final String NPCS = "npcs";
    private static final String RADIUS = "radius";
    private static final String RESIDENTS = "residents";
    private static final String NPC = "npc";
    private static final String ENTITY = "entity";
    private static final String PROFESSION = "profession";
    private static final String AT = "at";
    private static final String YAW = "yaw";
    private static final String FIND = "find";
    private static final String SLOPE = "slope";
    private static final String GAP = "gap";
    private static final String SINK = "sink";
    private static final String FRONT = "front";
    private static final String IGNORE_CLAIMS = "ignore_claims";

    private BuildCodec() {}

    static void encode(BuildRequest request, JsonObject json) {
        json.addProperty(ID, request.id().toString());
        json.addProperty(STRUCTURE, request.structure().toString());
        put(json, REPLACES, request.replaces());
        json.addProperty(SPEED, request.speed());
        json.addProperty(EFFECTS, request.effects());
        json.addProperty(ENTITIES, request.entities());
        put(json, FLAG, request.flag());
        json.addProperty(IGNORE_CLAIMS, request.ignoreClaims());
        if (request.site() instanceof BuildSite.Find find) {
            JsonObject entry = new JsonObject();
            entry.addProperty(RADIUS, find.radius());
            entry.addProperty(SLOPE, find.slope());
            entry.addProperty(GAP, find.gap());
            entry.addProperty(SINK, find.sink());
            put(entry, FRONT, find.front());
            json.add(FIND, entry);
        }
        if (!request.steps().equals(BuildStep.WHOLE)) {
            JsonArray steps = new JsonArray();
            for (BuildStep step : request.steps()) {
                JsonObject entry = new JsonObject();
                entry.addProperty(ID, step.id());
                entry.addProperty(PERCENT, step.percent());
                JsonArray needs = new JsonArray();
                step.needs().forEach(need -> needs.add(need(need)));
                entry.add(NEEDS, needs);
                steps.add(entry);
            }
            json.add(STEPS, steps);
        }
        if (request.crew().count() > 0) {
            JsonObject crew = new JsonObject();
            crew.addProperty(COUNT, request.crew().count());
            crew.addProperty(RADIUS, request.crew().radius());
            JsonArray npcs = new JsonArray();
            request.crew().npcs().forEach(npc -> npcs.add(npc.toString()));
            crew.add(NPCS, npcs);
            json.add(CREW, crew);
        }
        if (!request.residents().isEmpty()) {
            JsonArray residents = new JsonArray();
            request.residents().forEach(resident -> residents.add(resident(resident)));
            json.add(RESIDENTS, residents);
        }
    }

    static BuildRequest decode(JsonObject json, BuildSite place) {
        BuildSite site = place;
        if (json.has(FIND)) {
            JsonObject entry = json.getAsJsonObject(FIND);
            site = new BuildSite.Find(entry.get(RADIUS).getAsInt(), entry.get(SLOPE).getAsInt(), entry.get(GAP).getAsInt(), entry.get(SINK).getAsInt(),
                    entry.has(FRONT) ? BuildSite.Side.valueOf(entry.get(FRONT).getAsString()) : null);
        }
        List<BuildStep> steps = new ArrayList<>();
        for (JsonElement element : list(json, STEPS)) {
            JsonObject entry = element.getAsJsonObject();
            List<ItemTake> needs = new ArrayList<>();
            for (JsonElement need : list(entry, NEEDS)) {
                JsonObject item = need.getAsJsonObject();
                needs.add(new ItemTake(new ItemMatcher(id(item, ITEM), item.get(TAG).getAsBoolean(),
                        item.has(COMPONENTS) ? item.get(COMPONENTS).getAsString() : null), item.get(COUNT).getAsInt()));
            }
            steps.add(new BuildStep(entry.get(ID).getAsString(), entry.get(PERCENT).getAsInt(), needs));
        }
        BuildCrew crew = null;
        if (json.has(CREW)) {
            JsonObject entry = json.getAsJsonObject(CREW);
            List<TbId> npcs = new ArrayList<>();
            list(entry, NPCS).forEach(npc -> npcs.add(TbId.parse(npc.getAsString())));
            crew = new BuildCrew(entry.get(COUNT).getAsInt(), npcs, entry.get(RADIUS).getAsInt());
        }
        List<Resident> residents = new ArrayList<>();
        for (JsonElement element : list(json, RESIDENTS)) {
            JsonObject entry = element.getAsJsonObject();
            JsonArray at = entry.getAsJsonArray(AT);
            residents.add(new Resident(id(entry, NPC), id(entry, ENTITY), id(entry, PROFESSION), at.get(0).getAsDouble(), at.get(1).getAsDouble(),
                    at.get(2).getAsDouble(), entry.get(YAW).getAsFloat()));
        }
        return new BuildRequest(id(json, ID), id(json, STRUCTURE), id(json, REPLACES), site, null, json.get(SPEED).getAsDouble(),
                json.get(EFFECTS).getAsBoolean(), json.get(ENTITIES).getAsBoolean(),
                json.has(FLAG) ? VariableRef.parse(json.get(FLAG).getAsString(), VariableScope.GLOBAL) : null, steps, crew, residents,
                json.has(IGNORE_CLAIMS) && json.get(IGNORE_CLAIMS).getAsBoolean());
    }

    private static JsonObject need(ItemTake need) {
        JsonObject json = new JsonObject();
        json.addProperty(ITEM, need.matcher().id().toString());
        json.addProperty(TAG, need.matcher().tag());
        put(json, COMPONENTS, need.matcher().components());
        json.addProperty(COUNT, need.count());
        return json;
    }

    private static JsonObject resident(Resident resident) {
        JsonObject json = new JsonObject();
        put(json, NPC, resident.npc());
        put(json, ENTITY, resident.entity());
        put(json, PROFESSION, resident.profession());
        JsonArray at = new JsonArray();
        at.add(resident.x());
        at.add(resident.y());
        at.add(resident.z());
        json.add(AT, at);
        json.addProperty(YAW, resident.yaw());
        return json;
    }

    private static void put(JsonObject json, String key, Object valueOrNull) {
        if (valueOrNull != null) {
            json.addProperty(key, valueOrNull.toString());
        }
    }

    private static TbId id(JsonObject json, String key) {
        return json.has(key) ? TbId.parse(json.get(key).getAsString()) : null;
    }

    private static JsonArray list(JsonObject json, String key) {
        return json.has(key) ? json.getAsJsonArray(key) : new JsonArray();
    }
}
