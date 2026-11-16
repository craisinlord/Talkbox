package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record CameraStyle(CameraShape shape, TbId view, FreeShot free, CameraTune tune, Float fov, CameraMove move) {
    public static final CameraStyle OWN_EYES = of(CameraShape.EYES, CameraTune.NONE);

    public CameraStyle {
        Objects.requireNonNull(shape, "shape");
        Objects.requireNonNull(tune, "tune");
        Objects.requireNonNull(move, "move");
        if (shape == CameraShape.FREE) {
            Objects.requireNonNull(free, "free");
        }
    }

    public static CameraStyle of(CameraShape shape, CameraTune tune) {
        return new CameraStyle(shape, null, null, tune, null, CameraMove.DEFAULT);
    }

    public static CameraStyle view(TbId preset) {
        return new CameraStyle(CameraShape.EYES, preset, null, CameraTune.NONE, null, CameraMove.DEFAULT);
    }

    public boolean moves() {
        return shape.moves();
    }

    public boolean hasSides() {
        return shape.hasSides() && (free == null || free.mirror());
    }

    public CameraStyle tuned(CameraTune outer) {
        return new CameraStyle(shape, view, free, outer.over(tune), fov, move);
    }

    public CameraStyle level() {
        return new CameraStyle(shape, view, free, tune.level(), fov, move);
    }

    public CameraStyle placed() {
        return moves() ? this : new CameraStyle(CameraShape.OVER_SHOULDER, null, null, tune, fov, move);
    }
}
