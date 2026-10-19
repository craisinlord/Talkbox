package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record CameraPose(Vec3 position, float yaw, float pitch, float fov, float roll) {
    public static final double LOOK_DISTANCE = 10.0;

    public CameraPose {
        Objects.requireNonNull(position, "position");
    }

    public CameraPose(Vec3 position, float yaw, float pitch, float fov) {
        this(position, yaw, pitch, fov, 0f);
    }

    public boolean hasFov() {
        return !Float.isNaN(fov);
    }

    public Vec3 lookPoint() {
        return position.add(direction(yaw, pitch).scale(LOOK_DISTANCE));
    }

    public static Vec3 direction(double yawDegrees, double pitchDegrees) {
        double yaw = Math.toRadians(yawDegrees);
        double pitch = Math.toRadians(pitchDegrees);
        double horizontal = Math.cos(pitch);
        return new Vec3(-Math.sin(yaw) * horizontal, -Math.sin(pitch), Math.cos(yaw) * horizontal);
    }

    public CameraPose rolled(float degrees) {
        return new CameraPose(position, yaw, pitch, fov, degrees);
    }

    public CameraPose withFov(float degrees) {
        return new CameraPose(position, yaw, pitch, degrees, roll);
    }

    public static CameraPose looking(Vec3 position, Vec3 target, float fov) {
        Vec3 d = target.subtract(position);
        double horizontal = Math.sqrt(d.x() * d.x() + d.z() * d.z());
        float yaw;
        float pitch;
        if (horizontal < 1e-9 && Math.abs(d.y()) < 1e-9) {
            yaw = 0f;
            pitch = 0f;
        } else {
            yaw = (float) Math.toDegrees(Math.atan2(-d.x(), d.z()));
            pitch = (float) Math.toDegrees(Math.atan2(-d.y(), horizontal));
        }
        return new CameraPose(position, yaw, pitch, fov);
    }
}
