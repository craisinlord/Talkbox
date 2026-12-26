package com.craisinlord.talkbox.client.screen;

import net.minecraft.world.entity.LivingEntity;

final class PortraitPose {
    private static final float LOOK_DISTANCE = 40f;
    private static final float LOOK_DEGREES = 20f;
    private static final float FACING_VIEWER = 180f;

    private PortraitPose() {}

    static float degrees(float offset) {
        return (float) Math.atan(offset / LOOK_DISTANCE) * LOOK_DEGREES;
    }

    static void facingViewer(LivingEntity living, float turn, float tilt, Runnable draw) {
        float body = living.yBodyRot;
        float head = living.yHeadRot;
        float yaw = living.getYRot();
        float pitch = living.getXRot();
        living.yBodyRot = FACING_VIEWER + turn;
        living.yHeadRot = FACING_VIEWER + turn * 2f;
        living.setYRot(living.yHeadRot);
        living.setXRot(-tilt);
        try {
            draw.run();
        } finally {
            living.yBodyRot = body;
            living.yHeadRot = head;
            living.setYRot(yaw);
            living.setXRot(pitch);
        }
    }
}
