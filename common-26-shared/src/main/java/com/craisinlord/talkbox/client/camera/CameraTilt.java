package com.craisinlord.talkbox.client.camera;

import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.client.platform.McCamera;

public final class CameraTilt {
    private static final float STEP_DEGREES = 2f;

    private double step;

    public float apply(McCinematicView view, ConversationCamera conversation) {
        float roll = view.controlsCamera() ? view.frame().camera().roll() : conversation.roll();
        double next = Math.floor(roll / STEP_DEGREES);
        if (next != step) {
            step = next;
            McCamera.refreshVisibleSections();
        }
        return roll;
    }
}
