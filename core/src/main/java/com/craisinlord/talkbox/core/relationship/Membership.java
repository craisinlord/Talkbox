package com.craisinlord.talkbox.core.relationship;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record Membership(TbId faction, double weight) {
    public Membership {
        Objects.requireNonNull(faction, "faction");
        if (!Double.isFinite(weight)) {
            throw new IllegalArgumentException("weight must be finite");
        }
    }
}
