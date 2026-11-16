package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.api.camera.CameraShot;
import com.craisinlord.talkbox.core.api.camera.CameraView;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import java.util.Objects;

public final class ConversationRig {
    static final long RECONSIDER_MS = 1000L;

    private enum Phase { IDLE, FOCUSING, RELEASING }

    private enum Choice { UNDECIDED, OWN_EYES, RIGHT, LEFT }

    private record Goal(Vec3 position, float yaw, float pitch, float playerYaw, float playerPitch, Float presetFov) {}

    private Phase phase = Phase.IDLE;
    private CameraSettings settings = CameraSettings.DEFAULT;
    private CameraMove move = CameraMove.DEFAULT;
    private Choice choice = Choice.UNDECIDED;
    private Choice preferred = Choice.RIGHT;
    private long choiceMs;
    private boolean motion;
    private CameraStyle style = CameraStyle.OWN_EYES;
    private Float fovOverride;
    private Float presetFov;
    private float fovEffects;
    private Vec3 lastTarget;
    private float lastWidth;
    private float lastHeight;
    private float originalYaw;
    private float originalPitch;
    private long phaseStartMs;
    private float playerYaw;
    private float playerPitch;
    private Vec3 position;
    private float yaw;
    private float pitch;
    private Vec3 fromPosition;
    private float fromYaw;
    private float fromPitch;
    private float roll;
    private float fromRoll;
    private float fromPlayerYaw;
    private float fromPlayerPitch;
    private double fovScale = 1.0;
    private double fromFovScale = 1.0;
    private float fovProgress;

    public boolean active() {
        return phase != Phase.IDLE;
    }

    public boolean movesPlayer() {
        return active() && motion;
    }

    public float originalYaw() {
        return originalYaw;
    }

    public float originalPitch() {
        return originalPitch;
    }

    public void focus(long nowMs, float currentYaw, float currentPitch, CameraSettings settings, CameraOrder order) {
        this.settings = Objects.requireNonNull(settings, "settings");
        move = order.move();
        if (phase == Phase.IDLE) {
            originalYaw = currentYaw;
            originalPitch = currentPitch;
            position = null;
        }
        if (position == null) {
            yaw = currentYaw;
            pitch = currentPitch;
        }
        motion = !settings.disableMotion() && !CameraPresets.NONE.equals(order.preset());
        choice = Choice.UNDECIDED;
        style = settings.keepLevel() ? order.style().level() : order.style();
        fovOverride = order.fovOverride();
        presetFov = null;
        lastTarget = null;
        startPhase(Phase.FOCUSING, nowMs);
    }

    public void release(long nowMs) {
        if (phase == Phase.IDLE) {
            return;
        }
        move = CameraMove.DEFAULT;
        startPhase(Phase.RELEASING, nowMs);
    }

    public void reset() {
        phase = Phase.IDLE;
        choice = Choice.UNDECIDED;
        preferred = Choice.RIGHT;
        move = CameraMove.DEFAULT;
        style = CameraStyle.OWN_EYES;
        roll = 0f;
        fromRoll = 0f;
        fovOverride = null;
        presetFov = null;
        lastTarget = null;
        position = null;
        fromPosition = null;
        fovScale = 1.0;
        fromFovScale = 1.0;
        fovProgress = 0f;
    }

    public RigFrame frame(RigInput in) {
        if (phase == Phase.IDLE) {
            return RigFrame.STILL;
        }
        fovEffects = in.fovEffects();
        if (phase == Phase.RELEASING) {
            return releaseFrame(in);
        }
        RigFrame result = motion ? focusFrame(in) : RigFrame.STILL;
        fovProgress = progress(in.nowMs());
        return result;
    }

    public double applyFov(double original) {
        if (phase == Phase.IDLE || original <= 0.0) {
            return original;
        }
        double target = phase == Phase.FOCUSING && !settings.disableFovChange() ? targetFov(original) / original : 1.0;
        fovScale = fromFovScale + (target - fromFovScale) * fovProgress;
        return Math.abs(fovScale - 1.0) < 1.0e-6 ? original : original * fovScale;
    }

    private RigFrame focusFrame(RigInput in) {
        if (in.target() != null) {
            lastTarget = in.target();
            lastWidth = in.targetWidth();
            lastHeight = in.targetHeight();
        }
        if (lastTarget == null) {
            return position == null ? RigFrame.STILL : shown();
        }
        Goal goal = goal(in.withTarget(lastTarget, lastWidth, lastHeight));
        float t = progress(in.nowMs());
        presetFov = goal.presetFov();
        playerYaw = CameraMath.lerpAngle(fromPlayerYaw, goal.playerYaw(), t);
        playerPitch = CameraMath.lerp(fromPlayerPitch, goal.playerPitch(), t);
        yaw = CameraMath.lerpAngle(fromYaw, goal.yaw(), t);
        pitch = CameraMath.lerp(fromPitch, goal.pitch(), t);
        roll = CameraMath.lerp(fromRoll, style.tune().roll(), t);
        position = blend(goal.position(), in.eye(), t, done(in.nowMs()));
        return shown();
    }

    private RigFrame releaseFrame(RigInput in) {
        float t = progress(in.nowMs());
        boolean done = done(in.nowMs());
        fovProgress = t;
        RigFrame result = RigFrame.STILL;
        if (motion) {
            playerYaw = done ? originalYaw : CameraMath.lerpAngle(fromPlayerYaw, originalYaw, t);
            playerPitch = done ? originalPitch : CameraMath.lerp(fromPlayerPitch, originalPitch, t);
            yaw = done ? originalYaw : CameraMath.lerpAngle(fromYaw, originalYaw, t);
            pitch = done ? originalPitch : CameraMath.lerp(fromPitch, originalPitch, t);
            roll = done ? 0f : CameraMath.lerp(fromRoll, 0f, t);
            position = blend(null, in.eye(), t, done);
            result = shown();
        }
        if (done) {
            reset();
        }
        return result;
    }

    private Vec3 blend(Vec3 goal, Vec3 eye, float t, boolean done) {
        if (done) {
            return goal;
        }
        if (goal == null && fromPosition == null) {
            return null;
        }
        return Vec3.lerp(fromPosition == null ? eye : fromPosition, goal == null ? eye : goal, t);
    }

    private RigFrame shown() {
        if (position == null) {
            return new RigFrame(true, yaw, pitch, roll, null);
        }
        return new RigFrame(true, playerYaw, playerPitch, roll, new CameraPose(position, yaw, pitch, Float.NaN, roll));
    }

    private Goal goal(RigInput in) {
        Vec3 d = in.target().subtract(in.eye());
        float directYaw = CameraMath.yawTowards(d.x(), d.z());
        float directPitch = CameraMath.pitchTowards(d.x(), d.y(), d.z());
        CameraLens lens = lens(in.fov());
        CameraPose pose = movedPose(in, lens);
        if (pose != null) {
            return new Goal(pose.position(), pose.yaw(), pose.pitch(), directYaw, directPitch, null);
        }
        CameraView view = CameraPresets.frame(style.view(), new CameraShot(in.eye().x(), in.eye().y(), in.eye().z(), in.target().x(),
                in.target().y(), in.target().z(), in.fov(), in.nowMs() - phaseStartMs));
        if (view != null) {
            return new Goal(null, view.yaw(), view.pitch(), view.yaw(), view.pitch(), view.fov());
        }
        float framedPitch = CameraMath.clampPitch(directPitch + CameraMath.thirdsPitchOffset(lens.shownFov()));
        return new Goal(null, directYaw, framedPitch, directYaw, framedPitch, null);
    }

    private CameraPose movedPose(RigInput in, CameraLens lens) {
        if (!style.moves()) {
            return null;
        }
        if (choice == Choice.UNDECIDED) {
            choice = best(in, lens);
            choiceMs = in.nowMs();
        } else if (in.nowMs() - choiceMs >= RECONSIDER_MS && !clear(choice, in, lens)) {
            Choice next = best(in, lens);
            choiceMs = in.nowMs();
            if (next != choice) {
                choice = next;
                move = CameraMove.DEFAULT;
                startPhase(Phase.FOCUSING, in.nowMs());
            }
        }
        if (choice == Choice.OWN_EYES) {
            return null;
        }
        CameraFraming.Shot shot = CameraFraming.shot(style, side(choice), in.scene(), lens);
        return shot == null ? null : shot.pose();
    }

    private Choice best(RigInput in, CameraLens lens) {
        if (!style.hasSides()) {
            Choice only = style.tune().side() == CameraSide.LEFT ? Choice.LEFT : Choice.RIGHT;
            return clear(only, in, lens) ? only : Choice.OWN_EYES;
        }
        Choice first = style.free() == null ? preferred : Choice.RIGHT;
        if (style.tune().side() != null) {
            first = style.tune().side() == CameraSide.LEFT ? Choice.LEFT : Choice.RIGHT;
        }
        Choice other = first == Choice.LEFT ? Choice.RIGHT : Choice.LEFT;
        Choice found = clear(first, in, lens) ? first : clear(other, in, lens) ? other : Choice.OWN_EYES;
        if (style.free() == null && found != Choice.OWN_EYES) {
            preferred = found;
        }
        return found;
    }

    private boolean clear(Choice candidate, RigInput in, CameraLens lens) {
        if (candidate != Choice.RIGHT && candidate != Choice.LEFT) {
            return false;
        }
        CameraFraming.Shot shot = CameraFraming.shot(style, side(candidate), in.scene(), lens);
        return shot != null && shot.clear();
    }

    private static CameraSide side(Choice choice) {
        return choice == Choice.LEFT ? CameraSide.LEFT : CameraSide.RIGHT;
    }

    private CameraLens lens(float fov) {
        return settings.disableFovChange() ? CameraLens.plain(fov) : new CameraLens((float) unzoomedFov(fov), (float) targetFov(fov));
    }

    private double targetFov(double original) {
        return CameraLens.zoomed(unzoomedFov(original), style.tune().zoom());
    }

    private double unzoomedFov(double original) {
        if (fovOverride != null) {
            return fovOverride;
        }
        if (presetFov != null) {
            return presetFov;
        }
        if (style.fov() != null) {
            return style.fov();
        }
        return original * (1.0 - settings.fovPush() * fovEffects);
    }

    private float progress(long nowMs) {
        return move.progress(nowMs - phaseStartMs, settings.easeMs());
    }

    private boolean done(long nowMs) {
        return move.finished(nowMs - phaseStartMs, settings.easeMs());
    }

    private void startPhase(Phase next, long nowMs) {
        phase = next;
        phaseStartMs = nowMs;
        fromPosition = position;
        fromYaw = yaw;
        fromPitch = pitch;
        fromRoll = roll;
        fromPlayerYaw = position == null ? yaw : playerYaw;
        fromPlayerPitch = position == null ? pitch : playerPitch;
        fromFovScale = fovScale;
        fovProgress = 0f;
    }
}
