package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.sequence.SequenceEnums.CameraPath;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import java.util.List;
import java.util.function.Function;

public final class CameraSolver {
    private static final int CONTIGUOUS_MS = 1;

    private CameraSolver() {}

    public static int activeRunStart(List<Cue> camera, long timeMs) {
        int start = -1;
        for (int i = 0; i < camera.size(); i++) {
            Cue cue = camera.get(i);
            if (cue.atMs() > timeMs) {
                break;
            }
            if (cue.body() instanceof Cue.CameraRelease) {
                start = -1;
            } else if (start < 0) {
                start = i;
            }
        }
        return start;
    }

    public interface Shots {
        CameraPose pose(Cue cue, Cue.CameraKey key);

        default boolean settled(Cue cue) {
            return true;
        }
    }

    public static CameraPose solve(List<Cue> camera, long timeMs, CameraPose origin, Function<WireAnchor, Vec3> resolve, boolean cut,
            boolean noFov) {
        return solve(camera, timeMs, origin, resolve, (cue, key) -> origin, cut, noFov, false, Float.NaN);
    }

    public static CameraPose solve(List<Cue> camera, long timeMs, CameraPose origin, Function<WireAnchor, Vec3> resolve, Shots shots, boolean cut,
            boolean noFov, boolean level, float normalFov) {
        int first = activeRunStart(camera, timeMs);
        if (first < 0) {
            return null;
        }
        int current = first;
        while (current + 1 < camera.size() && camera.get(current + 1).atMs() <= timeMs) {
            current++;
        }
        int count = current - first + 1;
        Vec3[] points = new Vec3[count + 1];
        Vec3[] looks = new Vec3[count + 1];
        float[] fovs = new float[count + 1];
        float[] rolls = new float[count + 1];
        points[0] = origin.position();
        looks[0] = origin.lookPoint();
        fovs[0] = origin.fov();
        rolls[0] = origin.roll();
        int needed = firstNeeded(camera, first, count);
        for (int j = 1; j <= count; j++) {
            Cue cue = camera.get(first + j - 1);
            if (j < needed && (!isShot(cue) || shots.settled(cue))) {
                continue;
            }
            if (cue.body() instanceof Cue.CameraOrbit orbit) {
                points[j] = orbitPoint(orbit, 1, resolve);
                looks[j] = orbitLook(orbit, resolve);
                fovs[j] = orbit.fov() != null ? orbit.fov() : fovs[j - 1];
                rolls[j] = 0f;
                continue;
            }
            Cue.CameraKey key = (Cue.CameraKey) cue.body();
            if (key.shot() != null) {
                CameraPose shot = shots.pose(cue, key);
                points[j] = shot.position();
                looks[j] = shot.lookPoint();
                fovs[j] = shot.fov();
                rolls[j] = shot.roll();
                continue;
            }
            rolls[j] = key.roll() == null ? 0f : key.roll();
            points[j] = resolve.apply(key.position());
            looks[j] = lookPoint(key, points[j], points[j - 1], looks[j - 1], resolve);
            fovs[j] = key.fov() != null ? key.fov() : fovs[j - 1];
        }
        Cue currentCue = camera.get(current);
        if (currentCue.body() instanceof Cue.CameraOrbit orbit) {
            double progress = orbit.durationMs() <= 0 ? 1 : (timeMs - currentCue.atMs()) / (double) orbit.durationMs();
            double eased = cut ? 1 : orbit.easing().apply(Math.max(0, Math.min(1, progress)));
            float from = Float.isNaN(fovs[count - 1]) ? normalFov : fovs[count - 1];
            float to = fovs[count];
            float fov = noFov ? Float.NaN : Float.isNaN(from) || Float.isNaN(to) ? to : (float) (from + (to - from) * eased);
            return CameraPose.looking(orbitPoint(orbit, eased, resolve), orbitLook(orbit, resolve), fov).rolled(0f);
        }
        Cue.CameraKey key = (Cue.CameraKey) currentCue.body();
        double u = key.durationMs() <= 0 ? 1 : (timeMs - currentCue.atMs()) / (double) key.durationMs();
        double e = cut ? 1 : key.easing().apply(u);
        Vec3 position;
        Vec3 look;
        if (key.path() == CameraPath.SPLINE && !cut) {
            int previousStart = count >= 2 && contiguous(camera.get(current - 1), currentCue) ? count - 2 : count - 1;
            Cue next = current + 1 < camera.size() && camera.get(current + 1).body() instanceof Cue.CameraKey ? camera.get(current + 1) : null;
            Vec3 nextPoint = points[count];
            Vec3 nextLook = looks[count];
            Cue following = current + 1 < camera.size() ? camera.get(current + 1) : null;
            if (following != null && following.body() instanceof Cue.CameraOrbit orbit && contiguous(currentCue, following)) {
                nextPoint = orbitPoint(orbit, 0, resolve);
                nextLook = orbitLook(orbit, resolve);
            }
            if (next != null && contiguous(currentCue, next)) {
                Cue.CameraKey nextKey = (Cue.CameraKey) next.body();
                if (nextKey.shot() != null) {
                    CameraPose shot = shots.pose(next, nextKey);
                    nextPoint = shot.position();
                    nextLook = shot.lookPoint();
                } else {
                    nextPoint = resolve.apply(nextKey.position());
                    nextLook = lookPoint(nextKey, nextPoint, points[count], looks[count], resolve);
                }
            }
            position = Vec3.catmullRom(points[previousStart], points[count - 1], points[count], nextPoint, e);
            look = Vec3.catmullRom(looks[previousStart], looks[count - 1], looks[count], nextLook, e);
        } else {
            position = Vec3.lerp(points[count - 1], points[count], e);
            look = Vec3.lerp(looks[count - 1], looks[count], e);
        }
        float fov;
        if (noFov) {
            fov = Float.NaN;
        } else {
            float from = Float.isNaN(fovs[count - 1]) ? normalFov : fovs[count - 1];
            float to = fovs[count];
            fov = Float.isNaN(from) || Float.isNaN(to) ? to : (float) (from + (to - from) * e);
        }
        float roll = level ? 0f : (float) (rolls[count - 1] + (rolls[count] - rolls[count - 1]) * e);
        return CameraPose.looking(position, look, fov).rolled(roll);
    }

    private static int firstNeeded(List<Cue> camera, int first, int count) {
        for (int j = count - 2; j > 1; j--) {
            if (isShot(camera.get(first + j - 1))) {
                return j;
            }
        }
        return 1;
    }

    private static boolean isShot(Cue cue) {
        return cue.body() instanceof Cue.CameraKey key && key.shot() != null;
    }

    private static Vec3 orbitPoint(Cue.CameraOrbit orbit, double progress, Function<WireAnchor, Vec3> resolve) {
        return resolve.apply(orbit.center()).add(orbit.offsetAt(progress));
    }

    private static Vec3 orbitLook(Cue.CameraOrbit orbit, Function<WireAnchor, Vec3> resolve) {
        return resolve.apply(orbit.lookAt() != null ? orbit.lookAt() : orbit.center());
    }

    private static boolean contiguous(Cue before, Cue after) {
        return Math.abs(before.endMs() - after.atMs()) <= CONTIGUOUS_MS;
    }

    private static Vec3 lookPoint(Cue.CameraKey key, Vec3 position, Vec3 previousPosition, Vec3 previousLook,
            Function<WireAnchor, Vec3> resolve) {
        if (key.lookAt() != null) {
            return resolve.apply(key.lookAt());
        }
        if (key.hasAngles()) {
            return position.add(CameraPose.direction(key.yaw(), key.pitch()).scale(CameraPose.LOOK_DISTANCE));
        }
        return position.add(previousLook.subtract(previousPosition));
    }
}
