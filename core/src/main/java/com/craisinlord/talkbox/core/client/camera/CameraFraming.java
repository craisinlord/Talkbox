package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;

public final class CameraFraming {
    public record Shot(CameraPose pose, boolean clear) {}

    private record Close(double perHeight, double min, double max, double perExtraWidth, boolean clearsHead) {
        double distance(CameraBody subject) {
            return Math.max(min, Math.min(max, subject.height() * perHeight + subject.width() / 2.0 + reach(subject)));
        }

        private double reach(CameraBody subject) {
            double wide = Math.min(MAX_HEAD_REACH, extraWidth(subject)) * perExtraWidth;
            double squat = clearsHead ? Math.min(Math.min(MAX_SQUAT_REACH, subject.width()), subject.width() * SQUAT_RATIO - subject.height()) : 0.0;
            return Math.max(wide, squat);
        }
    }

    private record Profile(double fill, double min, double max, double stretch, double leanDegrees, double up, double rise, double minClear) {}

    private record Placed(Vec3 position, boolean clear) {}

    private static final double MAX_HEAD_REACH = 0.4;
    private static final double MAX_SQUAT_REACH = 0.6;
    private static final double SQUAT_RATIO = 2.2;
    private static final Close FACE = new Close(0.55, 0.7, 5.0, 1.0, true);
    private static final Close EXTREME_CLOSE = new Close(0.3, 0.85, 3.0, 2.0, true);
    private static final Close LOW_ANGLE = new Close(0.9, 1.6, 6.0, 2.0, false);
    private static final Close HIGH_ANGLE = new Close(1.1, 1.4, 7.0, 0.0, false);
    private static final Profile TWO_SHOT = new Profile(0.7, 1.8, 9.0, 1.0, 20.0, 0.1, 0.0, 0.8);
    private static final Profile WIDE = new Profile(0.7, 5.0, 16.0, 2.0, 30.0, 0.0, 0.22, 0.5);
    private static final double PLAYER_FACE_DEGREES = 25.0;
    private static final double ANGLE_DEGREES = 22.0;
    private static final double LOW_DEGREES = -30.0;
    private static final double HIGH_DEGREES = 38.0;
    private static final double AROUND_MIN_CLEAR = 0.75;
    private static final double RAISE_MIN_CLEAR = 0.5;
    private static final double SHOULDER_BACK = 1.3;
    private static final double SHOULDER_BACK_MARGIN = 0.7;
    private static final double SHOULDER_SIDE = 0.9;
    private static final double SHOULDER_SIDE_MARGIN = 0.6;
    private static final double SHOULDER_SIDE_PER_EXTRA_WIDTH = 0.6;
    private static final double SHOULDER_UP = 0.15;
    private static final double SHOULDER_MIN_CLEAR = 0.65;
    private static final double TWO_SHOT_MARGIN = 0.6;
    private static final double FREE_MIN_CLEAR = 0.65;
    private static final double SIGHT_CLEAR = 0.97;
    private static final double WALL_MARGIN = 0.1;
    private static final double EPSILON = 1.0e-4;

    private CameraFraming() {}

    public static Shot shot(CameraStyle style, CameraSide side, CameraScene scene, CameraLens lens) {
        CameraTune tune = style.tune();
        if (style.shape() == CameraShape.FACE) {
            return face(scene, FACE, tune, lens);
        }
        if (style.shape() == CameraShape.EXTREME_CLOSE) {
            return face(scene, EXTREME_CLOSE, tune, lens);
        }
        Vec3 forward = forward(scene);
        if (forward == null || !style.moves()) {
            return null;
        }
        Vec3 aside = side == CameraSide.LEFT ? new Vec3(forward.z(), 0, -forward.x()) : new Vec3(-forward.z(), 0, forward.x());
        switch (style.shape()) {
            case PLAYER_FACE:
                return around(scene, scene.player(), forward, aside, FACE, PLAYER_FACE_DEGREES, 0.0, tune, lens);
            case LOW_ANGLE:
                return around(scene, scene.npc(), forward.scale(-1), aside, LOW_ANGLE, ANGLE_DEGREES, LOW_DEGREES, tune, lens);
            case HIGH_ANGLE:
                return around(scene, scene.npc(), forward.scale(-1), aside, HIGH_ANGLE, ANGLE_DEGREES, HIGH_DEGREES, tune, lens);
            case OVER_SHOULDER:
                return shoulder(scene, scene.player(), scene.npc(), forward, aside, tune, lens);
            case REVERSE:
                return shoulder(scene, scene.npc(), scene.player(), forward.scale(-1), aside, tune, lens);
            case TWO_SHOT:
                return beside(scene, TWO_SHOT, forward, aside, tune, lens);
            case WIDE:
                return beside(scene, WIDE, forward, aside, tune, lens);
            default:
                return free(scene, style.free(), forward, aside, tune, lens);
        }
    }

    private static Shot face(CameraScene scene, Close close, CameraTune tune, CameraLens lens) {
        Vec3 eye = scene.player().eye();
        Vec3 target = scene.npc().eye();
        Vec3 back = eye.subtract(target);
        double distance = back.length();
        if (distance < EPSILON) {
            return null;
        }
        double wanted = close.distance(scene.npc()) * tune.distance();
        Vec3 level = wanted >= distance ? eye : target.add(back.scale(wanted / distance));
        boolean clear = clearFraction(scene.sight(), eye, level) >= SIGHT_CLEAR;
        Placed placed = raised(scene.sight(), level, tune.height());
        return new Shot(framed(placed.position(), target, tune, lens), clear && placed.clear() && sees(scene.sight(), placed.position(), target));
    }

    private static Shot around(CameraScene scene, CameraBody subject, Vec3 towards, Vec3 aside, Close close, double turnDegrees, double tiltDegrees,
            CameraTune tune, CameraLens lens) {
        double distance = close.distance(subject) * tune.distance();
        double turn = Math.toRadians(turnDegrees);
        double tilt = Math.toRadians(tiltDegrees);
        Vec3 direction = towards.scale(Math.cos(turn)).add(aside.scale(Math.sin(turn)));
        Vec3 wanted = subject.eye().add(direction.scale(distance * Math.cos(tilt)));
        double clear = clearFraction(scene.sight(), subject.eye(), wanted);
        Placed placed = raised(scene.sight(), Vec3.lerp(subject.eye(), wanted, clear), distance * Math.sin(tilt) + tune.height());
        boolean seen = clear >= AROUND_MIN_CLEAR && placed.clear() && sees(scene.sight(), placed.position(), subject.eye());
        return new Shot(framed(placed.position(), subject.eye(), tune, lens), seen);
    }

    private static Shot shoulder(CameraScene scene, CameraBody near, CameraBody far, Vec3 forward, Vec3 aside, CameraTune tune, CameraLens lens) {
        double back = Math.max(SHOULDER_BACK, near.width() + SHOULDER_BACK_MARGIN) * tune.distance();
        double across = Math.max(SHOULDER_SIDE, near.width() / 2.0 + SHOULDER_SIDE_MARGIN + extraWidth(near) * SHOULDER_SIDE_PER_EXTRA_WIDTH);
        Vec3 wanted = near.eye().add(forward.scale(-back)).add(aside.scale(across)).add(new Vec3(0, SHOULDER_UP + tune.height(), 0));
        double clear = clearFraction(scene.sight(), near.eye(), wanted);
        Vec3 position = Vec3.lerp(near.eye(), wanted, clear);
        boolean seen = clear >= SHOULDER_MIN_CLEAR && sees(scene.sight(), position, far.eye());
        return new Shot(framed(position, far.eye(), tune, lens), seen);
    }

    private static Shot beside(CameraScene scene, Profile profile, Vec3 forward, Vec3 aside, CameraTune tune, CameraLens lens) {
        Vec3 eye = scene.player().eye();
        Vec3 target = scene.npc().eye();
        double across = eye.distanceTo(target) / 2.0 + TWO_SHOT_MARGIN + scene.npc().width() / 2.0;
        double halfWidth = Math.tan(Math.toRadians(lens.normalFov()) / 2.0) * Math.max(0.5, scene.aspect()) * profile.fill();
        double fitting = Math.max(across / halfWidth, scene.npc().height() * 0.9);
        if (fitting > profile.max()) {
            return null;
        }
        double distance = Math.min(profile.max(), Math.max(profile.min(), fitting * profile.stretch())) * tune.distance();
        Vec3 middle = Vec3.lerp(eye, target, 0.5);
        double lean = Math.toRadians(profile.leanDegrees());
        Vec3 away = aside.scale(Math.cos(lean)).add(forward.scale(-Math.sin(lean)));
        Vec3 wanted = middle.add(away.scale(distance)).add(new Vec3(0, profile.up() + distance * profile.rise() + tune.height(), 0));
        double clear = clearFraction(scene.sight(), middle, wanted);
        Vec3 position = Vec3.lerp(middle, wanted, clear);
        boolean seen = clear >= profile.minClear() && sees(scene.sight(), position, target) && sees(scene.sight(), position, eye);
        return new Shot(framed(position, middle, tune, lens), seen);
    }

    private static Shot free(CameraScene scene, FreeShot free, Vec3 forward, Vec3 aside, CameraTune tune, CameraLens lens) {
        Vec3 from = point(scene, free.from());
        Vec3 look = point(scene, free.lookAt());
        Vec3 offset = free.offset().scale(tune.distance());
        Vec3 wanted = from.add(aside.scale(offset.x())).add(new Vec3(0, offset.y() + tune.height(), 0)).add(forward.scale(offset.z()));
        double clear = clearFraction(scene.sight(), from, wanted);
        Vec3 position = Vec3.lerp(from, wanted, clear);
        if (position.distanceTo(look) < EPSILON) {
            return null;
        }
        return new Shot(framed(position, look, tune, lens), clear >= FREE_MIN_CLEAR && sees(scene.sight(), position, look));
    }

    private static double extraWidth(CameraBody body) {
        return Math.max(0.0, body.width() - CameraBody.DEFAULT_WIDTH);
    }

    private static Vec3 point(CameraScene scene, FreeShot.Point point) {
        switch (point) {
            case PLAYER:
                return scene.player().eye();
            case NPC:
                return scene.npc().eye();
            default:
                return Vec3.lerp(scene.player().eye(), scene.npc().eye(), 0.5);
        }
    }

    private static Placed raised(SightLines sight, Vec3 from, double height) {
        if (Math.abs(height) < EPSILON) {
            return new Placed(from, true);
        }
        Vec3 wanted = from.add(new Vec3(0, height, 0));
        double clear = clearFraction(sight, from, wanted);
        return new Placed(Vec3.lerp(from, wanted, clear), clear >= RAISE_MIN_CLEAR);
    }

    private static Vec3 forward(CameraScene scene) {
        double dx = scene.npc().eye().x() - scene.player().eye().x();
        double dz = scene.npc().eye().z() - scene.player().eye().z();
        double length = Math.hypot(dx, dz);
        return length < EPSILON ? null : new Vec3(dx / length, 0, dz / length);
    }

    private static CameraPose framed(Vec3 position, Vec3 look, CameraTune tune, CameraLens lens) {
        Vec3 d = look.subtract(position);
        float pitch = CameraMath.clampPitch(CameraMath.pitchTowards(d.x(), d.y(), d.z()) + CameraMath.thirdsPitchOffset(lens.shownFov()));
        return new CameraPose(position, CameraMath.yawTowards(d.x(), d.z()), pitch, Float.NaN, tune.roll());
    }

    private static boolean sees(SightLines sight, Vec3 from, Vec3 to) {
        return sight.clearFraction(from, to) >= SIGHT_CLEAR;
    }

    private static double clearFraction(SightLines sight, Vec3 from, Vec3 to) {
        double clear = 1.0;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 offset = new Vec3((corner & 1) == 0 ? -WALL_MARGIN : WALL_MARGIN, (corner & 2) == 0 ? -WALL_MARGIN : WALL_MARGIN,
                    (corner & 4) == 0 ? -WALL_MARGIN : WALL_MARGIN);
            clear = Math.min(clear, sight.clearFraction(from.add(offset), to.add(offset)));
        }
        return Double.isNaN(clear) ? 0.0 : Math.max(0.0, Math.min(1.0, clear));
    }
}
