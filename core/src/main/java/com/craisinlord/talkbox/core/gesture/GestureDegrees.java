package com.craisinlord.talkbox.core.gesture;

import com.craisinlord.talkbox.core.api.gesture.GestureFigure;

public final class GestureDegrees implements GestureFigure {
    private final GesturePose pose;

    public GestureDegrees(GesturePose pose) {
        this.pose = pose;
    }

    private void set(GestureChannel channel, float... value) {
        for (int i = 0; i < value.length; i++) {
            value[i] *= channel.unit(i);
        }
        channel.apply(value, pose);
    }

    @Override
    public void head(float pitch, float yaw, float roll) {
        set(GestureChannel.HEAD, pitch, yaw, roll);
    }

    @Override
    public void body(float pitch, float yaw, float roll) {
        set(GestureChannel.BODY, pitch, yaw, roll);
    }

    @Override
    public void rightArm(float pitch, float yaw, float roll) {
        set(GestureChannel.RIGHT_ARM, pitch, yaw, roll);
    }

    @Override
    public void leftArm(float pitch, float yaw, float roll) {
        set(GestureChannel.LEFT_ARM, pitch, yaw, roll);
    }

    @Override
    public void rightLeg(float pitch, float yaw, float roll) {
        set(GestureChannel.RIGHT_LEG, pitch, yaw, roll);
    }

    @Override
    public void leftLeg(float pitch, float yaw, float roll) {
        set(GestureChannel.LEFT_LEG, pitch, yaw, roll);
    }

    @Override
    public void bend(float degrees) {
        set(GestureChannel.BEND, degrees);
    }

    @Override
    public void twist(float degrees) {
        set(GestureChannel.TWIST, degrees);
    }

    @Override
    public void lean(float degrees) {
        set(GestureChannel.LEAN, degrees);
    }

    @Override
    public void shoulderLift(float pixels) {
        set(GestureChannel.SHOULDER_LIFT, pixels);
    }

    @Override
    public void move(float x, float y, float z) {
        set(GestureChannel.MOVE, x, y, z);
    }
}
