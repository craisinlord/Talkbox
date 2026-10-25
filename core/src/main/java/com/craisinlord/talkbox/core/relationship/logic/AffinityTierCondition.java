package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.relationship.TierSet;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Optional;

public record AffinityTierCondition(TbId npc, List<String> tiers, boolean exact) implements Condition {
    public AffinityTierCondition {
        tiers = List.copyOf(tiers);
        if (tiers.isEmpty()) {
            throw new IllegalArgumentException("tiers must not be empty");
        }
    }

    public static AffinityTierCondition exactly(TbId npc, String tier) {
        return new AffinityTierCondition(npc, List.of(tier), true);
    }

    public static AffinityTierCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new AffinityTierCondition(RelationshipJson.npc(obj, ctx), RelationshipJson.tiers(obj, ctx),
                JsonFields.optBool(obj, "exact", false, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> target = ContextRefs.npc(ctx, npc);
        RelationshipView view = ctx.relationships();
        if (target.isEmpty() || !view.available()) {
            return false;
        }
        return matches(view.tiers(target.get()), view.tier(target.get()), tiers, exact);
    }

    static boolean matches(TierSet set, Optional<Tier> current, List<String> tiers, boolean exact) {
        if (current.isEmpty()) {
            return false;
        }
        if (tiers.size() > 1 || exact) {
            return tiers.contains(current.get().id());
        }
        int needed = set.rank(tiers.get(0));
        return needed >= 0 && set.rank(current.get().id()) >= needed;
    }

    @Override
    public String describe() {
        return "Affinity tier with " + RelationshipJson.npcLabel(npc) + " is " + RelationshipJson.tierLabel(tiers, exact);
    }
}
