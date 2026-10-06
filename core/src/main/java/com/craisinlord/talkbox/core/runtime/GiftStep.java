package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.debug.TraceEvent;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.relationship.server.GiftOutcome;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.state.Variables;
import java.util.UUID;

final class GiftStep {
    static final String GIFT_ITEM = "gift_item";
    static final String GIFT_CATEGORY = "gift_category";
    static final String GIFT_AMOUNT = "gift_amount";

    record Outcome(Target next, TraceEvent trace) {}

    private GiftStep() {}

    static Outcome give(Node.Gift gift, ActionContext context, String ref, UUID session) {
        TbId npc = gift.npc() != null ? gift.npc() : context.npcId().orElse(null);
        GiftOutcome outcome = npc == null ? GiftOutcome.UNAVAILABLE
                : context.relationshipControl().giveGift(npc, gift.count(), context.world(), context.effects());
        Target next;
        switch (outcome.result()) {
            case GIVEN:
                next = gift.forCategory(outcome.category());
                Variables variables = context.variables();
                variables.set(new VariableRef(VariableScope.SESSION, GIFT_ITEM), Value.of(outcome.item() == null ? "" : outcome.item().toString()));
                variables.set(new VariableRef(VariableScope.SESSION, GIFT_CATEGORY), Value.of(outcome.category().id()));
                variables.set(new VariableRef(VariableScope.SESSION, GIFT_AMOUNT), Value.of(outcome.amount()));
                break;
            case REFUSED:
                next = gift.orThen(gift.onRefused());
                break;
            case EMPTY:
                next = gift.orThen(gift.onEmpty());
                break;
            case LIMIT:
                next = gift.orThen(gift.onLimit());
                break;
            default:
                next = gift.then();
                break;
        }
        boolean warning = outcome.result() == GiftOutcome.Result.UNAVAILABLE;
        return new Outcome(next, new TraceEvent.GiftGiven(session, ref, npc,
                warning ? (npc == null ? "no NPC in context" : "relationships unavailable") : outcome.describe(), Guard.describe(next), warning));
    }
}
