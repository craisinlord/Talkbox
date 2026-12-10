package com.craisinlord.talkbox.core.behavior.load;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.load.parse.Keys;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

public final class PlaceParser {
    private PlaceParser() {}

    public static PlaceRef parse(JsonElement json, ParseContext ctx) throws ContentException {
        if (json == null || json.isJsonNull()) {
            throw ctx.fail("Missing place");
        }
        if (JsonFields.isString(json)) {
            return named(JsonFields.asToken(json, ctx), ctx);
        }
        if (json.isJsonArray()) {
            return new PlaceRef.Point(position(json, ctx), null);
        }
        if (json.isJsonObject()) {
            JsonObject obj = json.getAsJsonObject();
            if (JsonFields.has(obj, "relative_to")) {
                JsonFields.warnUnknown(obj, ctx, java.util.List.of("relative_to", "offset"));
                PlaceRef base = relativeBase(JsonFields.requireToken(obj, "relative_to", ctx), ctx.at("relative_to"));
                Vec3 offset = JsonFields.has(obj, "offset") ? position(obj.get("offset"), ctx.at("offset")) : Vec3.ZERO;
                return new PlaceRef.Relative(base, offset);
            }
            if (JsonFields.has(obj, "ship")) {
                JsonFields.warnUnknown(obj, ctx, java.util.List.of("ship", "pos", "dimension"));
                String ship = JsonFields.requireString(obj, "ship", ctx);
                if (ship.isBlank()) {
                    throw ctx.at("ship").fail("\"ship\" needs a ship name");
                }
                TbId dimension = JsonFields.optId(obj, "dimension", ContextRefs.MINECRAFT, ctx);
                Vec3 offset = JsonFields.has(obj, "pos") ? position(obj.get("pos"), ctx.at("pos")) : Vec3.ZERO;
                return new PlaceRef.Point(offset, dimension, ship.trim());
            }
            if (JsonFields.has(obj, "pos")) {
                JsonFields.warnUnknown(obj, ctx, java.util.List.of("pos", "dimension"));
                TbId dimension = JsonFields.optId(obj, "dimension", ContextRefs.MINECRAFT, ctx);
                return new PlaceRef.Point(position(obj.get("pos"), ctx.at("pos")), dimension);
            }
            throw ctx.fail("A place object needs \"pos\" or \"relative_to\"");
        }
        throw ctx.fail("Expected a place name, [x, y, z] or an object but found " + json);
    }

    public static PlaceRef parseStored(JsonElement json, ParseContext ctx) throws ContentException {
        PlaceRef place = parse(json, ctx);
        if (place instanceof PlaceRef.Here || place instanceof PlaceRef.Player) {
            throw ctx.fail("\"" + place + "\" is not a fixed place; use coordinates or another place");
        }
        return place;
    }

    public static Vec3 position(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() != 3) {
            throw ctx.fail("Expected [x, y, z] but found " + json);
        }
        double x = JsonFields.asNumber(array.get(0), ctx.at(0));
        double y = JsonFields.asNumber(array.get(1), ctx.at(1));
        double z = JsonFields.asNumber(array.get(2), ctx.at(2));
        Vec3 pos = new Vec3(x, y, z);
        if (!pos.isFinite()) {
            throw ctx.fail("Coordinates must be finite");
        }
        return pos;
    }

    public static String placeName(String name, ParseContext ctx) throws ContentException {
        return Keys.requireValid(name, "place name", ctx);
    }

    private static PlaceRef named(String name, ParseContext ctx) throws ContentException {
        switch (name) {
            case PlaceRef.HOME_NAME:
                return PlaceRef.HOME;
            case PlaceRef.HERE_NAME:
                return PlaceRef.HERE;
            case PlaceRef.PLAYER_NAME:
                return PlaceRef.PLAYER;
            default:
                return new PlaceRef.Named(placeName(name, ctx));
        }
    }

    private static PlaceRef relativeBase(String name, ParseContext ctx) throws ContentException {
        return PlaceRef.NPC_NAME.equals(name) ? PlaceRef.HERE : named(name, ctx);
    }
}
