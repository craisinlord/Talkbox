package com.craisinlord.talkbox.core.client.camera;

import java.util.Objects;

public record CameraScene(CameraBody player, CameraBody npc, float aspect, SightLines sight) {
    public CameraScene {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(sight, "sight");
    }
}
