package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record CameraBody(Vec3 eye, double width, double height) {
    public static final double DEFAULT_WIDTH = 0.6;
    public static final double DEFAULT_HEIGHT = 1.8;

    public CameraBody {
        Objects.requireNonNull(eye, "eye");
    }

    public static CameraBody at(Vec3 eye) {
        return new CameraBody(eye, DEFAULT_WIDTH, DEFAULT_HEIGHT);
    }
}
