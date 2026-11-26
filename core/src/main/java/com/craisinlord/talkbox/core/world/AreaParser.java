package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

public final class AreaParser {
    public static final String BOX = "box";
    public static final String SPHERE = "sphere";
    public static final double MAX_RADIUS = 4096.0;
    public static final int MAX_COORDINATE = 30_000_000;

    private AreaParser() {}

    public static Area parse(JsonObject owner, ParseContext ctx) throws ContentException {
        boolean box = JsonFields.has(owner, BOX);
        boolean sphere = JsonFields.has(owner, SPHERE);
        if (box == sphere) {
            throw ctx.fail("A region needs exactly one of \"box\" or \"sphere\"");
        }
        return box ? box(owner.get(BOX), ctx.at(BOX)) : sphere(owner.get(SPHERE), ctx.at(SPHERE));
    }

    public static Area.Box box(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("from", "to"));
        int[] from = blockPos(JsonFields.require(obj, "from", ctx), ctx.at("from"));
        int[] to = blockPos(JsonFields.require(obj, "to", ctx), ctx.at("to"));
        return Area.Box.of(from[0], from[1], from[2], to[0], to[1], to[2]);
    }

    public static Area.Sphere sphere(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, List.of("center", "radius"));
        double[] center = point(JsonFields.require(obj, "center", ctx), ctx.at("center"));
        double radius = JsonFields.requireDouble(obj, "radius", ctx);
        if (!(radius > 0) || radius > MAX_RADIUS) {
            throw ctx.at("radius").fail("Radius must be above 0 and at most " + (int) MAX_RADIUS + " blocks");
        }
        return new Area.Sphere(center[0], center[1], center[2], radius);
    }

    private static int[] blockPos(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = triple(json, ctx);
        int[] result = new int[3];
        for (int i = 0; i < 3; i++) {
            result[i] = JsonFields.asInt(array.get(i), -MAX_COORDINATE, MAX_COORDINATE, ctx.at(i));
        }
        return result;
    }

    private static double[] point(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = triple(json, ctx);
        double[] result = new double[3];
        for (int i = 0; i < 3; i++) {
            result[i] = JsonFields.asNumber(array.get(i), ctx.at(i));
            if (Math.abs(result[i]) > MAX_COORDINATE) {
                throw ctx.at(i).fail("Coordinate is outside the world");
            }
        }
        return result;
    }

    private static JsonArray triple(JsonElement json, ParseContext ctx) throws ContentException {
        JsonArray array = JsonFields.array(json, ctx);
        if (array.size() != 3) {
            throw ctx.fail("Expected [x, y, z]");
        }
        return array;
    }
}
