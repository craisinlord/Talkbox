package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.OptionalDouble;

public record ShipMovingCondition(String ship, TbId dimension, double speed) implements Condition {
    public static final double DEFAULT_SPEED = 0.5;

    public static ShipMovingCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        String ship = ShipNames.required(obj, ctx);
        TbId dimension = JsonFields.optId(obj, "dimension", "minecraft", ctx);
        double speed = JsonFields.optDouble(obj, "speed", DEFAULT_SPEED, ctx);
        if (!(speed >= 0)) {
            throw ctx.at("speed").fail("\"speed\" must be 0 or more");
        }
        ShipNames.note(ctx);
        return new ShipMovingCondition(ship, dimension, speed);
    }

    @Override
    public boolean test(EvalContext ctx) {
        OptionalDouble current = ShipFrames.speed(dimension, ship);
        return current.isPresent() && current.getAsDouble() > speed;
    }

    @Override
    public String describe() {
        return String.format(Locale.ROOT, "The ship %s moves faster than %.1f blocks a second", ship, speed);
    }
}
