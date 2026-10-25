package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.GiftCategory;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.craisinlord.talkbox.core.relationship.Tier;

public interface ChangeSink {
    ChangeSink NONE = new ChangeSink() {};

    default void affinityChanged(TbId npc, double old, double now, Tier oldTier, Tier newTier, Notify notify) {}

    default void reputationChanged(TbId faction, double old, double now, Tier oldTier, Tier newTier, Notify notify) {}

    default void giftGiven(TbId npc, TbId item, GiftCategory category, double amount) {}
}
