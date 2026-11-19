package com.craisinlord.talkbox.core.gesture;

final class GestureMotions {
    private static final float TURN = (float) (Math.PI * 2.0);

    private GestureMotions() {}

    static void wave(float t, GesturePose out) {
        out.right.set(-0.15f, 0f, 2.45f + 0.32f * swing(t, 2.2f));
        out.headRoll = 0.06f;
    }

    static void nod(float t, GesturePose out) {
        out.headPitch = 0.34f * dip(t, 2.2f);
    }

    static void shakeHead(float t, GesturePose out) {
        out.headYaw = 0.42f * swing(t, 1.8f);
    }

    static void point(float t, GesturePose out) {
        out.right.set(-1.5f, -0.12f, 0f);
        out.headPitch = -0.04f;
    }

    static void shrug(float t, GesturePose out) {
        out.bothArms(-0.45f, -0.55f, 0.5f);
        out.shoulderLift = 1.3f;
        out.headRoll = 0.16f;
        out.headPitch = 0.06f;
    }

    static void bow(float t, GesturePose out) {
        out.bend = 0.62f;
        out.headPitch = 0.28f;
        out.right.set(-0.75f, -0.75f, 0f);
    }

    static void clap(float t, GesturePose out) {
        out.bothArms(-1.15f, 0.28f + 0.22f * swing(t, 3.2f), 0f);
        out.headPitch = 0.05f;
    }

    static void cheer(float t, GesturePose out) {
        out.bothArms(-2.75f + 0.28f * swing(t, 2.6f), 0f, -0.32f);
        out.headPitch = -0.16f;
        out.shoulderLift = 0.5f;
    }

    static void salute(float t, GesturePose out) {
        out.right.set(-2.5f, -0.42f, 0f);
        out.headPitch = -0.06f;
    }

    static void think(float t, GesturePose out) {
        out.right.set(-1.85f, -0.62f, 0f);
        out.left.set(-0.85f, 0.72f, 0f);
        out.headPitch = 0.12f;
        out.headRoll = 0.1f;
        out.headYaw = 0.12f * swing(t, 0.35f);
    }

    static void facepalm(float t, GesturePose out) {
        out.right.set(-2.15f, -0.74f, 0f);
        out.headPitch = 0.36f;
        out.headYaw = 0.05f * swing(t, 1.1f);
    }

    static void beckon(float t, GesturePose out) {
        out.right.set(-1.35f - 0.35f * dip(t, 1.7f), -0.1f, 0.08f);
        out.headPitch = 0.12f * dip(t, 1.7f);
    }

    static void laugh(float t, GesturePose out) {
        float shake = swing(t, 4.2f);
        out.bothArms(-0.72f, 0.62f, 0f);
        out.headPitch = -0.2f + 0.07f * shake;
        out.bend = 0.07f + 0.04f * shake;
        out.shoulderLift = 0.4f + 0.35f * shake;
    }

    static void sigh(float t, GesturePose out) {
        float breath = Gesture.ease(t / 0.7f) - Gesture.ease((t - 0.8f) / 0.6f);
        out.shoulderLift = breath - 0.7f * (1f - breath);
        out.headPitch = 0.34f - 0.3f * breath;
        out.bend = 0.12f * (1f - breath);
    }

    static void startled(float t, GesturePose out) {
        out.bothArms(-0.95f, -0.2f, 0.5f);
        out.headPitch = -0.2f;
        out.bend = -0.14f;
        out.shoulderLift = 1f;
    }

    static void offer(float t, GesturePose out) {
        out.right.set(-1.05f, -0.14f, 0f);
        out.headPitch = 0.1f;
        out.bend = 0.05f;
    }

    static void shakeFist(float t, GesturePose out) {
        out.right.set(-1.95f + 0.28f * swing(t, 3.4f), -0.1f, 0.1f);
        out.headPitch = 0.12f;
        out.bend = 0.08f;
    }

    static void cry(float t, GesturePose out) {
        float sob = swing(t, 3.4f);
        out.bothArms(-2f, 0.55f, 0f);
        out.headPitch = 0.42f;
        out.bend = 0.16f + 0.03f * sob;
        out.shoulderLift = 0.3f + 0.3f * sob;
    }

    static void crossArms(float t, GesturePose out) {
        out.bothArms(-0.95f, 0.68f, 0.1f);
    }

    private static float swing(float seconds, float hertz) {
        return (float) Math.sin(seconds * hertz * TURN);
    }

    private static float dip(float seconds, float hertz) {
        return 0.5f - 0.5f * (float) Math.cos(seconds * hertz * TURN);
    }
}
