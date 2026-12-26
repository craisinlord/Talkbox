package com.craisinlord.talkbox.core.team;

import com.craisinlord.talkbox.core.ability.AbilityIntegrations;
import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.Comparison;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Objects;
import java.util.Optional;

public record InTeamCondition(Comparison members) implements Condition {
    public InTeamCondition {
        Objects.requireNonNull(members, "members");
    }

    public static InTeamCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx).deepCopy();
        obj.remove("type");
        Comparison members = Comparison.isPresent(obj) ? Comparison.parse(obj, ctx) : Comparison.atLeast(1);
        if (!AbilityIntegrations.active(AbilityIntegrations.TEAMS) && !AbilityIntegrations.active(AbilityIntegrations.TEAMS_AND_CLAIMS)) {
            ctx.info("No team mod is active, so this condition is always false");
        }
        return new InTeamCondition(members);
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<String> team = Teams.GLOBAL.teamOf(ctx.playerId());
        return team.isPresent() && members.test((double) Teams.GLOBAL.members(team.get()).size());
    }

    @Override
    public String describe() {
        return "Requires a team with members " + members.describe();
    }
}
