package com.craisinlord.talkbox.core.relationship.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.relationship.TierSet;
import java.util.Optional;

public interface RelationshipView {
    RelationshipView NONE = new RelationshipView() {};

    default boolean available() {
        return false;
    }

    default double affinity(TbId npc) {
        return 0;
    }

    default TierSet tiers(TbId npc) {
        return TierSet.EMPTY;
    }

    default Optional<Tier> tier(TbId npc) {
        return npc == null ? Optional.empty() : tiers(npc).tierFor(affinity(npc));
    }

    default double reputation(TbId faction) {
        return 0;
    }

    default TierSet reputationTiers(TbId faction) {
        return TierSet.EMPTY;
    }

    default Optional<Tier> reputationTier(TbId faction) {
        return faction == null ? Optional.empty() : reputationTiers(faction).tierFor(reputation(faction));
    }

    default boolean giftedToday(TbId npc) {
        return false;
    }
}
