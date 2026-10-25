package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record WalkToAction(TbId npc, PlaceRef to, double speed, boolean await, int timeoutTicks, Then then) implements Action {
    public static final int DEFAULT_TIMEOUT_SECONDS = 30;
    private static final List<String> FIELDS = List.of("type", "npc", "to", "speed", "wait", "timeout", "then");

    public WalkToAction {
        Objects.requireNonNull(to, "to");
        then = then == null ? Then.STAY : then;
    }

    public static WalkToAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, FIELDS);
        return new WalkToAction(BehaviorJson.npc(obj, ctx), PlaceParser.parse(JsonFields.require(obj, "to", ctx), ctx.at("to")),
                BehaviorParser.speed(obj, "speed", BehaviorPlan.DEFAULT_SPEED, ctx), JsonFields.optBool(obj, "wait", false, ctx),
                BehaviorParser.seconds(obj, "timeout", DEFAULT_TIMEOUT_SECONDS, ctx), BehaviorJson.then(obj, Then.STAY, ctx));
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        Optional<TbId> event = ctx.npcDirector().walkTo(npc, to, speed, then, await);
        if (await && event.isPresent()) {
            return new ActionResult.AwaitEvent(event.get(), timeoutTicks);
        }
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Walk " + BehaviorJson.npcLabel(npc) + " to " + to + (await ? " and wait" : "");
    }
}
