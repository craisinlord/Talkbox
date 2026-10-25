package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

final class RelationshipJson {
    private RelationshipJson() {}

    static TbId npc(JsonObject obj, ParseContext ctx) throws ContentException {
        return JsonFields.optId(obj, "npc", ctx.defaultNamespace(), ctx);
    }

    static TbId faction(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "faction")) {
            throw ctx.fail("Missing \"faction\"");
        }
        return JsonFields.requireId(obj, "faction", ctx.defaultNamespace(), ctx);
    }

    static List<String> tiers(JsonObject obj, ParseContext ctx) throws ContentException {
        JsonElement element = JsonFields.require(obj, "tier", ctx);
        List<String> tiers = new ArrayList<>();
        if (element.isJsonArray()) {
            JsonArray array = element.getAsJsonArray();
            if (array.isEmpty()) {
                throw ctx.at("tier").fail("\"tier\" needs at least one tier id");
            }
            for (int i = 0; i < array.size(); i++) {
                tiers.add(JsonFields.asToken(array.get(i), ctx.at("tier").at(i)));
            }
        } else {
            tiers.add(JsonFields.asToken(element, ctx.at("tier")));
        }
        return tiers;
    }

    static Notify notify(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "notify")) {
            return null;
        }
        JsonElement element = obj.get("notify");
        if (element.isJsonPrimitive() && ((JsonPrimitive) element).isBoolean()) {
            return element.getAsBoolean() ? Notify.TIER : Notify.NONE;
        }
        String name = JsonFields.asToken(element, ctx.at("notify"));
        return Notify.byName(name).orElseThrow(() -> ctx.at("notify").fail("Unknown notify '" + name + "'; expected none, tier or always"));
    }

    static double number(JsonObject obj, String key, ParseContext ctx) throws ContentException {
        double value = JsonFields.requireDouble(obj, key, ctx);
        if (!Double.isFinite(value)) {
            throw ctx.at(key).fail("Expected a finite number");
        }
        return value;
    }

    static String npcLabel(TbId npc) {
        return npc == null ? "this NPC" : npc.toString();
    }

    static String tierLabel(List<String> tiers, boolean exact) {
        if (tiers.size() > 1) {
            return "one of " + String.join(", ", tiers);
        }
        return (exact ? "exactly " : "at least ") + tiers.get(0);
    }
}
