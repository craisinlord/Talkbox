package com.craisinlord.talkbox.core.facing;

public record Facing(float bodyYaw, float headYaw, float pitch) {
    public Facing {
        if (!Float.isFinite(bodyYaw) || !Float.isFinite(headYaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("facing " + bodyYaw + ", " + headYaw + ", " + pitch + " is not finite");
        }
        bodyYaw = FacingMath.wrapDegrees(bodyYaw);
        headYaw = FacingMath.wrapDegrees(headYaw);
        pitch = FacingMath.clamp(pitch, FacingMath.MAX_PITCH);
    }

    public boolean closeTo(Facing other, float degrees) {
        return other != null && Math.abs(FacingMath.wrapDegrees(bodyYaw - other.bodyYaw)) <= degrees
                && Math.abs(FacingMath.wrapDegrees(headYaw - other.headYaw)) <= degrees && Math.abs(pitch - other.pitch) <= degrees;
    }
}
