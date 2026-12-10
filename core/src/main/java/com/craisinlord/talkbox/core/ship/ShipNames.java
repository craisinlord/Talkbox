package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.google.gson.JsonObject;

final class ShipNames {
    private ShipNames() {}

    static String optional(JsonObject obj, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(obj, "ship")) {
            return null;
        }
        return required(obj, ctx);
    }

    static String required(JsonObject obj, ParseContext ctx) throws ContentException {
        String ship = JsonFields.requireString(obj, "ship", ctx).trim();
        if (ship.isEmpty()) {
            throw ctx.at("ship").fail("\"ship\" needs a ship name");
        }
        return ship;
    }

    static void note(ParseContext ctx) {
        if (!AbilityIntegrations.active(AbilityIntegrations.AERONAUTICS)) {
            ctx.info("Create Aeronautics is not active, so this is always false");
        }
    }
}
