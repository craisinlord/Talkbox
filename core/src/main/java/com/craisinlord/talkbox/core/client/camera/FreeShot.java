package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record FreeShot(Point from, Vec3 offset, Point lookAt, boolean mirror) {
    public enum Point { PLAYER, NPC, MIDDLE }

    public FreeShot {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(offset, "offset");
        Objects.requireNonNull(lookAt, "lookAt");
    }
}
