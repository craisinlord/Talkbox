package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record RelationshipProfile(TbId id, double min, double max, double start, TierSet tiers, GiftRules gifts, Notify notifyMode, boolean journal) {
    public static final TbId DEFAULT_ID = TbId.talkbox("default");
    public static final RelationshipProfile DEFAULT =
            new RelationshipProfile(DEFAULT_ID, -100, 100, 0, TierSet.DEFAULT, GiftRules.DEFAULT, Notify.TIER, true);

    public RelationshipProfile {
        Objects.requireNonNull(id, "id");
        if (!(min < max)) {
            throw new IllegalArgumentException("min must be below max");
        }
        tiers = tiers == null ? TierSet.EMPTY : tiers;
        gifts = gifts == null ? GiftRules.DEFAULT : gifts;
        notifyMode = notifyMode == null ? Notify.TIER : notifyMode;
        start = clamp(start, min, max);
    }

    public double clamp(double value) {
        return clamp(value, min, max);
    }

    public static double clamp(double value, double min, double max) {
        if (Double.isNaN(value)) {
            return min;
        }
        return Math.max(min, Math.min(max, value));
    }
}
