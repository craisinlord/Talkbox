package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.DirectiveHook;
import com.craisinlord.talkbox.core.behavior.LeadRequest;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.behavior.load.PlaceParser;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.ActionResult;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record LeadAction(TbId npc, LeadRequest request) implements Action {
    private static final List<String> FIELDS = List.of("type", "npc", "to", "via", "speed", "wait_distance", "resume_distance",
            "arrive_distance", "give_up", "on_arrive", "on_give_up", "then");

    public LeadAction {
        Objects.requireNonNull(request, "request");
    }

    public static LeadAction parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        JsonFields.warnUnknown(obj, ctx, FIELDS);
        PlaceRef to = PlaceParser.parse(JsonFields.require(obj, "to", ctx), ctx.at("to"));
        List<PlaceRef> via = new ArrayList<>();
        JsonArray array = JsonFields.optArray(obj, "via", ctx);
        if (array != null) {
            for (int i = 0; i < array.size(); i++) {
                via.add(PlaceParser.parse(array.get(i), ctx.at("via").at(i)));
            }
        }
        double wait = BehaviorParser.distance(obj, "wait_distance", LeadRequest.DEFAULT_WAIT, ctx);
        double resume = BehaviorParser.distance(obj, "resume_distance", LeadRequest.DEFAULT_RESUME, ctx);
        if (resume > wait) {
            throw ctx.at("resume_distance").fail("\"resume_distance\" must not be larger than \"wait_distance\"");
        }
        double arrive = BehaviorParser.distance(obj, "arrive_distance", LeadRequest.DEFAULT_ARRIVE, ctx);
        DirectiveHook onArrive = DirectiveHook.parse(obj.get("on_arrive"), ctx.at("on_arrive"), LogicReader.REGISTRIES);
        DirectiveHook onGiveUp = DirectiveHook.parse(obj.get("on_give_up"), ctx.at("on_give_up"), LogicReader.REGISTRIES);
        LeadRequest request = new LeadRequest(to, via, BehaviorParser.speed(obj, "speed", LeadRequest.DEFAULT_SPEED, ctx), wait, resume, arrive,
                BehaviorParser.seconds(obj, "give_up", LeadRequest.DEFAULT_GIVE_UP_SECONDS, ctx), onArrive, onGiveUp,
                BehaviorJson.then(obj, Then.STAY, ctx));
        return new LeadAction(BehaviorJson.npc(obj, ctx), request);
    }

    @Override
    public ActionResult execute(ActionContext ctx) {
        ctx.npcDirector().lead(npc, request);
        return ActionResult.done();
    }

    @Override
    public String describe() {
        return "Lead the player with " + BehaviorJson.npcLabel(npc) + " to " + request.to();
    }
}
