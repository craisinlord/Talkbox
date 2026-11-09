package com.craisinlord.talkbox.core.api.gesture;

public interface GestureFigure {
    void head(float pitch, float yaw, float roll);

    void body(float pitch, float yaw, float roll);

    void rightArm(float pitch, float yaw, float roll);

    void leftArm(float pitch, float yaw, float roll);

    void rightLeg(float pitch, float yaw, float roll);

    void leftLeg(float pitch, float yaw, float roll);

    void bend(float degrees);

    void twist(float degrees);

    void lean(float degrees);

    void shoulderLift(float pixels);

    void move(float x, float y, float z);
}
