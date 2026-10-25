package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.relationship.GiftRules;
import com.craisinlord.talkbox.core.relationship.RelationshipCatalog;
import com.craisinlord.talkbox.core.relationship.state.RelationshipState;
import com.craisinlord.talkbox.core.world.HeldStack;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.Optional;

public final class GiftService {
    private GiftService() {}

    public static GiftCategory categorize(RelationshipCatalog.EffectiveNpc npc, HeldStack held) {
        return held == null ? GiftCategory.NEUTRAL : npc.table().categorize(held.item(), held.tags());
    }

    public static boolean limitReached(RelationshipState.NpcEntry entry, GiftRules rules, long day) {
        if (rules.perDay() > 0 && entry.giftsOn(day) >= rules.perDay()) {
            return true;
        }
        return rules.perWeek() > 0 && entry.giftsInWeek(RelationshipState.weekOf(day)) >= rules.perWeek();
    }

    public static boolean giftedOn(RelationshipState.NpcEntry entry, long day) {
        return entry.giftsOn(day) > 0;
    }

    public static GiftOutcome give(RelationshipCatalog.EffectiveNpc npc, RelationshipState state, int count, WorldView world,
            WorldEffects effects, long day) {
        if (world == null || effects == null) {
            return GiftOutcome.UNAVAILABLE;
        }
        int wanted = Math.max(1, count);
        Optional<HeldStack> held = world.heldItem();
        if (held.isEmpty() || held.get().count() <= 0) {
            return GiftOutcome.EMPTY_HAND;
        }
        HeldStack stack = held.get();
        GiftCategory category = categorize(npc, stack);
        if (category == GiftCategory.REFUSED) {
            return GiftOutcome.refused(stack.item());
        }
        if (limitReached(state.npc(npc.npc()), npc.gifts(), day)) {
            return GiftOutcome.limit(category, stack.item());
        }
        if (stack.count() < wanted) {
            return GiftOutcome.empty(stack.item());
        }
        int taken = effects.takeHeldItem(wanted);
        if (taken < wanted) {
            return GiftOutcome.empty(stack.item());
        }
        state.recordGift(npc.npc(), day, stack.item());
        return GiftOutcome.given(category, stack.item(), taken, npc.gifts().value(category));
    }
}
