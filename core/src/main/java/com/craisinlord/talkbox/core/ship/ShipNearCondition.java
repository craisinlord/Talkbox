package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalDouble;

public record ShipNearCondition(String ship, PlaceRef.Point at, double radius) implements Condition {
    public static final double DEFAULT_RADIUS = 16;

    public static ShipNearCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        String ship = ShipNames.required(obj, ctx);
        PlaceRef.Point at = null;
        if (JsonFields.has(obj, "at")) {
            PlaceRef place = PlaceParser.parse(obj.get("at"), ctx.at("at"));
            if (!(place instanceof PlaceRef.Point point) || point.onShip()) {
                throw ctx.at("at").fail("\"at\" needs coordinates: [x, y, z] or {\"pos\": [x, y, z], \"dimension\": ...}");
            }
            at = point;
        }
        double radius = JsonFields.optDouble(obj, "radius", DEFAULT_RADIUS, ctx);
        if (!(radius > 0)) {
            throw ctx.at("radius").fail("\"radius\" must be greater than 0");
        }
        ShipNames.note(ctx);
        return new ShipNearCondition(ship, at, radius);
    }

    @Override
    public boolean test(EvalContext ctx) {
        if (at == null) {
            OptionalDouble distance = ShipFrames.distance(ship, ctx.playerId());
            return distance.isPresent() && distance.getAsDouble() <= radius;
        }
        Optional<Vec3> center = ShipFrames.resolve(at.dimension(), ship, Vec3.ZERO);
        return center.isPresent() && center.get().distanceTo(at.pos()) <= radius;
    }

    @Override
    public String describe() {
        String where = at == null ? "the player" : String.format(Locale.ROOT, "%.0f %.0f %.0f", at.pos().x(), at.pos().y(), at.pos().z());
        return String.format(Locale.ROOT, "The ship %s is within %.0f blocks of %s", ship, radius, where);
    }
}
