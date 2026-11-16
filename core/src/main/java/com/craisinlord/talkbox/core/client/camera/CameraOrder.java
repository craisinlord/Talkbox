package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record CameraOrder(TbId preset, CameraStyle style, Float fovOverride, CameraMove move) {
    public CameraOrder {
        Objects.requireNonNull(preset, "preset");
        Objects.requireNonNull(style, "style");
        move = (move == null ? CameraMove.DEFAULT : move).over(style.move());
    }
}
