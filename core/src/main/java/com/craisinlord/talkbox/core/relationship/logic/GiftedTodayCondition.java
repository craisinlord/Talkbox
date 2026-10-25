package com.craisinlord.talkbox.core.relationship.logic;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.expr.ContextRefs;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Optional;

public record GiftedTodayCondition(TbId npc) implements Condition {
    public static GiftedTodayCondition parse(JsonElement json, ParseContext ctx) throws ContentException {
        JsonObject obj = JsonFields.objectOrEmpty(json, ctx);
        return new GiftedTodayCondition(RelationshipJson.npc(obj, ctx));
    }

    @Override
    public boolean test(EvalContext ctx) {
        Optional<TbId> target = ContextRefs.npc(ctx, npc);
        return target.isPresent() && ctx.relationships().giftedToday(target.get());
    }

    @Override
    public String describe() {
        return "Gave " + RelationshipJson.npcLabel(npc) + " a gift today";
    }
}
