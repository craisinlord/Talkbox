package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.Objects;

public record ReputationTierCondition(TbId faction, List<String> tiers, boolean exact) implements Condition {
    public ReputationTierCondition {
        Objects.requireNonNull(faction, "faction");
        tiers = List.copyOf(tiers);
        if (tiers.isEmpty()) {
            throw new IllegalArgumentException("tiers must not be empty");
        }
    }

    public static ReputationTierCondition exactly(TbId faction, String tier) {
        return new ReputationTierCondition(faction, List.of(tier), true);
    }

    public static ReputationTierCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new ReputationTierCondition(RelationshipJson.faction(obj, ctx), RelationshipJson.tiers(obj, ctx),
                JsonFields.optBool(obj, "exact", false, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        RelationshipView view = ctx.relationships();
        return view.available() && AffinityTierCondition.matches(view.reputationTiers(faction), view.reputationTier(faction), tiers, exact);
    }

    @Override
    public String describe() {
        return "Reputation tier with " + faction + " is " + RelationshipJson.tierLabel(tiers, exact);
    }
}
