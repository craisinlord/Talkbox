package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.Notify;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;

public interface RelationshipControl {
    RelationshipControl NONE = new RelationshipControl() {};

    default boolean addAffinity(TbId npc, double amount, boolean spill, Notify notify) {
        return false;
    }

    default boolean setAffinity(TbId npc, double value) {
        return false;
    }

    default boolean resetAffinity(TbId npc) {
        return false;
    }

    default boolean addReputation(TbId faction, double amount, boolean spill) {
        return false;
    }

    default boolean setReputation(TbId faction, double value) {
        return false;
    }

    default GiftOutcome giveGift(TbId npc, int count, WorldView world, WorldEffects effects) {
        return GiftOutcome.UNAVAILABLE;
    }
}
