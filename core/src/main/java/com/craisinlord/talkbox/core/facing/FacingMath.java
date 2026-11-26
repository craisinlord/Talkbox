package com.craisinlord.talkbox.core.facing;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Optional;

public final class FacingMath {
    public static final float MAX_PITCH = 90f;
    public static final double MIN_DISTANCE = 0.05;
    public static final float HEAD_LEAD = 1.5f;
    public static final float TURN_MAX_HEAD_YAW = 60f;
    public static final long MIN_TURN_MILLIS = 120L;
    public static final long MAX_TURN_MILLIS = 400L;
    public static final float MILLIS_PER_DEGREE = 2.5f;

    private FacingMath() {}

    public static float wrapDegrees(float degrees) {
        float wrapped = degrees % 360f;
        if (wrapped >= 180f) {
            wrapped -= 360f;
        }
        if (wrapped < -180f) {
            wrapped += 360f;
        }
        return wrapped;
    }

    public static float clamp(float value, float limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    public static float yawTowards(Vec3 from, Vec3 to) {
        return (float) Math.toDegrees(Math.atan2(from.x() - to.x(), to.z() - from.z()));
    }

    public static float pitchTowards(Vec3 from, Vec3 to) {
        double dx = to.x() - from.x();
        double dz = to.z() - from.z();
        return (float) -Math.toDegrees(Math.atan2(to.y() - from.y(), Math.sqrt(dx * dx + dz * dz)));
    }

    public static Optional<Facing> towards(FacingBody body) {
        double dx = body.target().x() - body.eyes().x();
        double dz = body.target().z() - body.eyes().z();
        if (body.mode() == FacingMode.NONE || !body.eyes().isFinite() || !body.target().isFinite()
                || dx * dx + dz * dz < MIN_DISTANCE * MIN_DISTANCE) {
            return Optional.empty();
        }
        float yaw = yawTowards(body.eyes(), body.target());
        float pitch = clamp(pitchTowards(body.eyes(), body.target()), body.maxPitch());
        if (body.mode() == FacingMode.FULL) {
            return Optional.of(new Facing(yaw, yaw, pitch));
        }
        float still = body.current().bodyYaw();
        float head = still + clamp(wrapDegrees(yaw - still), body.maxHeadYaw());
        return Optional.of(new Facing(still, head, pitch));
    }

    public static long turnMillis(Facing from, Facing to) {
        float degrees = Math.max(Math.abs(wrapDegrees(to.bodyYaw() - from.bodyYaw())),
                Math.max(Math.abs(wrapDegrees(to.headYaw() - from.headYaw())), Math.abs(to.pitch() - from.pitch())));
        return Math.max(MIN_TURN_MILLIS, Math.min(MAX_TURN_MILLIS, Math.round(degrees * MILLIS_PER_DEGREE)));
    }

    public static Facing between(Facing from, Facing to, float progress) {
        if (progress >= 1f) {
            return to;
        }
        float t = Math.max(0f, progress);
        float lead = ease(Math.min(1f, t * HEAD_LEAD));
        float body = turn(from.bodyYaw(), to.bodyYaw(), ease(t));
        float head = turn(from.headYaw(), to.headYaw(), lead);
        float reach = Math.max(TURN_MAX_HEAD_YAW, Math.max(Math.abs(wrapDegrees(from.headYaw() - from.bodyYaw())),
                Math.abs(wrapDegrees(to.headYaw() - to.bodyYaw()))));
        return new Facing(body, body + clamp(wrapDegrees(head - body), reach), from.pitch() + (to.pitch() - from.pitch()) * lead);
    }

    private static float turn(float from, float to, float t) {
        return from + wrapDegrees(to - from) * t;
    }

    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }
}
