package com.craisinlord.talkbox.core.behavior.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.ship.VoyageClock;
import com.craisinlord.talkbox.core.ship.VoyageSpec;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

public record VoyageCondition(TbId npc, Boolean docked, String stop) implements Condition {
    private static final Function<TbId, Optional<VoyageSpec>> RUNNING = id -> RunningServer.get()
            .flatMap(server -> server.content().content().npc(id))
            .map(NpcDefinition::plan)
            .map(BehaviorPlan::voyage);
    private static volatile Function<TbId, Optional<VoyageSpec>> voyages = RUNNING;

    public static VoyageCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        Boolean docked = null;
        if (JsonFields.has(obj, "state")) {
            String state = JsonFields.requireToken(obj, "state", ctx).toLowerCase(Locale.ROOT);
            if (!state.equals("docked") && !state.equals("sailing")) {
                throw ctx.at("state").fail("\"state\" must be docked or sailing");
            }
            docked = state.equals("docked");
        }
        String stop = JsonFields.has(obj, "stop") ? JsonFields.requireToken(obj, "stop", ctx) : null;
        return new VoyageCondition(BehaviorJson.npc(obj, ctx), docked, stop);
    }

    public static void lookup(Function<TbId, Optional<VoyageSpec>> lookup) {
        voyages = lookup == null ? RUNNING : lookup;
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> id = npc != null ? Optional.of(npc) : ctx.npcId();
        Optional<VoyageSpec> spec = id.flatMap(voyages);
        if (spec.isEmpty()) {
            return false;
        }
        VoyageClock.State state = VoyageClock.at(spec.get(), ContextRefs.timeOfDay(ctx));
        if (docked != null && docked != state.docked()) {
            return false;
        }
        return stop == null || spec.get().stopIndex(stop).map(index -> index == state.stop()).orElse(false);
    }

    @Override
    public String describe() {
        String what = docked == null ? "on its voyage" : docked ? "docked" : "sailing";
        String where = stop == null ? "" : (docked != null && !docked ? " toward " : " at ") + stop;
        return BehaviorJson.npcLabel(npc) + "'s ship is " + what + where;
    }
}
