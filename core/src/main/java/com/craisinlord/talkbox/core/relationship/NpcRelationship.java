package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;

public record NpcRelationship(
        TbId profile,
        Double startOverride,
        TierSet tiersOverride,
        List<Membership> memberships,
        GiftTable gifts,
        GiftOverride giftRulesOverride,
        Boolean journal) {
    public static final NpcRelationship NONE = new NpcRelationship(null, null, null, List.of(), GiftTable.EMPTY, GiftOverride.NONE, null);

    public NpcRelationship {
        memberships = memberships == null ? List.of() : List.copyOf(memberships);
        gifts = gifts == null ? GiftTable.EMPTY : gifts;
        giftRulesOverride = giftRulesOverride == null ? GiftOverride.NONE : giftRulesOverride;
    }

    public TbId profileOrDefault() {
        return profile == null ? RelationshipProfile.DEFAULT_ID : profile;
    }
}
