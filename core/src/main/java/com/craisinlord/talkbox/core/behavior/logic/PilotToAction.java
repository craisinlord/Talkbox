package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.google.gson.JsonElement;
import java.util.Objects;

public record PilotToAction(TbId npc, PlaceRef to, PilotOrder order, boolean playerShip) implements Action {
    private static final String[] FIELDS = {"type", "npc", "to", "ship", "player_ship", "speed", "assist", "altitude", "land"};

    public PilotToAction {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(order, "order");
    }

    public static PilotToAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonFields f = JsonFields.of(json, ctx, FIELDS);
        PlaceRef to = PlaceParser.parse(f.require("to"), f.at("to"));
        String ship = f.has("ship") ? f.requireString("ship").trim() : null;
        boolean playerShip = f.optBool("player_ship", false);
        if (playerShip && ship != null) {
            throw f.at("player_ship").fail("Use \"ship\" or \"player_ship\", not both");
        }
        PilotOrder order = PilotOrder.parse(f, ship);
        TbId npc = BehaviorJson.npc(f.json(), ctx);
        f.finish();
        if (!AbilityIntegrations.active(AbilityIntegrations.AERONAUTICS)) {
            ctx.info("Create Aeronautics is not active, so this action does nothing");
        }
        return new PilotToAction(npc, to, order, playerShip);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().pilot(npc, to, order, playerShip);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        String ship = playerShip ? "the player's ship" : order.ship() != null ? "the ship " + order.ship() : "its ship";
        return BehaviorJson.npcLabel(npc) + " flies " + ship + " to " + to;
    }
}
