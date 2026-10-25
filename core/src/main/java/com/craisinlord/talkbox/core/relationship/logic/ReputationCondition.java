package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.craisinlord.talkbox.core.relationship.server.RelationshipView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;

public record ReputationCondition(TbId faction, Comparison comparison) implements Condition {
    public ReputationCondition {
        Objects.requireNonNull(faction, "faction");
        Objects.requireNonNull(comparison, "comparison");
    }

    public static ReputationCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.object(json, ctx);
        return new ReputationCondition(RelationshipJson.faction(obj, ctx), Comparison.parse(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        RelationshipView view = ctx.relationships();
        return view.available() && comparison.test(view.reputation(faction));
    }

    @Override
    public String describe() {
        return "Reputation with " + faction + " " + comparison.describe();
    }
}
