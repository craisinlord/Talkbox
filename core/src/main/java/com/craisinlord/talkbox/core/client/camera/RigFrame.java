package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.client.CameraPose;

public record RigFrame(boolean turnsPlayer, float yaw, float pitch, float roll, CameraPose pose) {
    public static final RigFrame STILL = new RigFrame(false, 0f, 0f, 0f, null);

    public boolean movesCamera() {
        return pose != null;
    }
}
