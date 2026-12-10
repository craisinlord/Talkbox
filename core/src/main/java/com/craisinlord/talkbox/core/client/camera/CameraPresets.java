package com.craisinlord.talkbox.core.client.camera;

import com.craisinlord.talkbox.core.addon.AddonErrors;
import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.camera.CameraPreset;
import com.craisinlord.talkbox.core.api.camera.CameraShot;
import com.craisinlord.talkbox.core.api.camera.CameraView;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class CameraPresets {
    public static final TbId DEFAULT = TbId.talkbox("default");
    public static final TbId NONE = TbId.talkbox("none");
    public static final TbId FACE = TbId.talkbox("face");
    public static final TbId OVER_SHOULDER = TbId.talkbox("over_shoulder");
    public static final TbId TWO_SHOT = TbId.talkbox("two_shot");
    public static final TbId EXTREME_CLOSE = TbId.talkbox("extreme_close");
    public static final TbId PLAYER_FACE = TbId.talkbox("player_face");
    public static final TbId REVERSE = TbId.talkbox("reverse");
    public static final TbId WIDE = TbId.talkbox("wide");
    public static final TbId LOW_ANGLE = TbId.talkbox("low_angle");
    public static final TbId HIGH_ANGLE = TbId.talkbox("high_angle");
    public static final TbId AUTO = TbId.talkbox("auto");
    public static final double EXTREME_CLOSE_ZOOM = 1.4;
    public static final float MAX_PITCH = 90f;
    public static final float MIN_FOV = 10f;
    public static final float MAX_FOV = 150f;

    private static final Map<TbId, CameraStyle> STYLES = styles();
    public static final Set<TbId> BUILT_IN = builtInIds();

    private CameraPresets() {}

    private static Map<TbId, CameraStyle> styles() {
        Map<TbId, CameraStyle> styles = new LinkedHashMap<>();
        styles.put(DEFAULT, CameraStyle.OWN_EYES);
        styles.put(FACE, CameraStyle.of(CameraShape.FACE, CameraTune.NONE));
        styles.put(EXTREME_CLOSE, CameraStyle.of(CameraShape.EXTREME_CLOSE, new CameraTune(null, EXTREME_CLOSE_ZOOM, 1.0, 0.0, 0f)));
        styles.put(PLAYER_FACE, CameraStyle.of(CameraShape.PLAYER_FACE, CameraTune.NONE));
        styles.put(OVER_SHOULDER, CameraStyle.of(CameraShape.OVER_SHOULDER, CameraTune.NONE));
        styles.put(REVERSE, CameraStyle.of(CameraShape.REVERSE, CameraTune.NONE));
        styles.put(TWO_SHOT, CameraStyle.of(CameraShape.TWO_SHOT, CameraTune.NONE));
        styles.put(WIDE, CameraStyle.of(CameraShape.WIDE, CameraTune.NONE));
        styles.put(LOW_ANGLE, CameraStyle.of(CameraShape.LOW_ANGLE, CameraTune.NONE));
        styles.put(HIGH_ANGLE, CameraStyle.of(CameraShape.HIGH_ANGLE, CameraTune.NONE));
        styles.put(AUTO, CameraStyle.of(CameraShape.TWO_SHOT, CameraTune.NONE));
        return Collections.unmodifiableMap(styles);
    }

    private static Set<TbId> builtInIds() {
        Set<TbId> ids = new LinkedHashSet<>(STYLES.keySet());
        ids.add(NONE);
        return Collections.unmodifiableSet(ids);
    }

    public static CameraStyle builtIn(TbId id) {
        return STYLES.get(id);
    }

    public static String unknownProblem(TbId id) {
        Set<TbId> addons = AddonTypes.CAMERA_PRESETS.ids();
        boolean checkable = TbId.DEFAULT_NAMESPACE.equals(id.namespace())
                || addons.stream().anyMatch(known -> known.namespace().equals(id.namespace()));
        if (!checkable || BUILT_IN.contains(id) || addons.contains(id)) {
            return null;
        }
        Set<String> names = new LinkedHashSet<>();
        BUILT_IN.forEach(known -> names.add(known.toString()));
        addons.forEach(known -> names.add(known.toString()));
        return "Unknown camera preset '" + id + "'" + Suggestions.didYouMean(id.toString(), names);
    }

    public static void warnUnknown(TbId id, TbId used) {
        if (!AddonTypes.CAMERA_PRESETS.contains(id)) {
            AddonErrors.warnOnce(AddonErrors.CAMERA, id, "Talkbox: unknown camera preset " + id + "; using " + used);
        }
    }

    public static CameraView frame(TbId id, CameraShot shot) {
        if (id == null || BUILT_IN.contains(id)) {
            return null;
        }
        Optional<CameraPreset> preset = AddonTypes.CAMERA_PRESETS.get(id);
        if (preset.isEmpty()) {
            warnUnknown(id, DEFAULT);
            return null;
        }
        if (AddonErrors.isReported(AddonErrors.CAMERA, id)) {
            return null;
        }
        try {
            CameraView view = preset.get().frame(shot);
            if (view == null) {
                return null;
            }
            if (!Float.isFinite(view.yaw()) || !Float.isFinite(view.pitch()) || !Float.isFinite(view.fov())) {
                throw new IllegalStateException("not a finite view: " + view);
            }
            return new CameraView(view.yaw(), Math.max(-MAX_PITCH, Math.min(MAX_PITCH, view.pitch())),
                    Math.max(MIN_FOV, Math.min(MAX_FOV, view.fov())));
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.CAMERA, id, e);
            return null;
        }
    }
}
