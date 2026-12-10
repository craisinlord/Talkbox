package com.craisinlord.talkbox.core.ship;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public record OnShipCondition(String ship, boolean npc) implements Condition {
    public static OnShipCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        String ship = ShipNames.optional(obj, ctx);
        String who = JsonFields.optToken(obj, "who", "player", ctx).toLowerCase(Locale.ROOT);
        if (!who.equals("player") && !who.equals("npc")) {
            throw ctx.at("who").fail("\"who\" must be player or npc");
        }
        ShipNames.note(ctx);
        return new OnShipCondition(ship, who.equals("npc"));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<UUID> who = npc ? ctx.npcStatus().map(NpcStatus::entity).flatMap(OnShipCondition::uuid) : Optional.ofNullable(ctx.playerId());
        Optional<String> on = who.flatMap(ShipFrames::carrying);
        return on.isPresent() && (ship == null || ship.equalsIgnoreCase(on.get()));
    }

    @Override
    public String describe() {
        return (npc ? "The NPC" : "The player") + " is aboard " + (ship == null ? "a ship" : "the ship " + ship);
    }

    static Optional<UUID> uuid(String text) {
        try {
            return text == null ? Optional.empty() : Optional.of(UUID.fromString(text));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
