package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record RigInput(long nowMs, Vec3 eye, Vec3 target, float targetWidth, float targetHeight, float fov, float fovEffects, float aspect,
        SightLines sight, float playerWidth, float playerHeight) {
    public RigInput(long nowMs, Vec3 eye, Vec3 target, float targetWidth, float targetHeight, float fov, float fovEffects, float aspect,
            SightLines sight) {
        this(nowMs, eye, target, targetWidth, targetHeight, fov, fovEffects, aspect, sight, (float) CameraBody.DEFAULT_WIDTH,
                (float) CameraBody.DEFAULT_HEIGHT);
    }

    public RigInput {
        Objects.requireNonNull(eye, "eye");
        Objects.requireNonNull(sight, "sight");
    }

    public RigInput withTarget(Vec3 newTarget, float width, float height) {
        return new RigInput(nowMs, eye, newTarget, width, height, fov, fovEffects, aspect, sight, playerWidth, playerHeight);
    }

    public CameraScene scene() {
        return new CameraScene(new CameraBody(eye, playerWidth, playerHeight), new CameraBody(target, targetWidth, targetHeight), aspect, sight);
    }
}
