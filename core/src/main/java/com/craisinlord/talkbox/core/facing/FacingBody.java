package com.craisinlord.talkbox.core.facing;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record FacingBody(FacingMode mode, Vec3 eyes, Vec3 target, Facing current, float maxHeadYaw, float maxPitch) {
    public FacingBody {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(eyes, "eyes");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(current, "current");
    }

    public FacingBody lookingAt(Vec3 point) {
        return new FacingBody(mode, eyes, point, current, maxHeadYaw, maxPitch);
    }
}
