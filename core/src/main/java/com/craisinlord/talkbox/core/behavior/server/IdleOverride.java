package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import java.util.Objects;

public record IdleOverride(Activity activity, PlaceRef.Point at, long until, boolean untilBlockChange, String blockId) {
    public IdleOverride {
        Objects.requireNonNull(activity, "activity");
        Objects.requireNonNull(at, "at");
    }

    public boolean expired(long now, String scheduledBlock) {
        if (until > 0 && now >= until) {
            return true;
        }
        return untilBlockChange && !Objects.equals(blockId, scheduledBlock);
    }
}
