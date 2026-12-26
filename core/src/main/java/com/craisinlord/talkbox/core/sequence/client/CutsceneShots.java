package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.client.camera.CameraBody;
import com.craisinlord.talkbox.core.client.camera.CameraFraming;
import com.craisinlord.talkbox.core.client.camera.CameraLens;
import com.craisinlord.talkbox.core.client.camera.CameraLibrary;
import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.client.camera.CameraScene;
import com.craisinlord.talkbox.core.client.camera.CameraShape;
import com.craisinlord.talkbox.core.client.camera.CameraSide;
import com.craisinlord.talkbox.core.client.camera.CameraStyle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

final class CutsceneShots implements CameraSolver.Shots {
    private static final Vec3 EYES = new Vec3(0, Anchor.EYE_HEIGHT, 0);

    private final CinematicView view;
    private final Supplier<CameraLibrary> cameras;
    private final Function<WireAnchor, Vec3> resolve;
    private final Map<Cue, CameraSide> sides = new IdentityHashMap<>();
    private CameraSide lastSide = CameraSide.RIGHT;
    private float normalFov = CinematicView.DEFAULT_FOV;
    private boolean keepFov;

    CutsceneShots(CinematicView view, Supplier<CameraLibrary> cameras, Function<WireAnchor, Vec3> resolve) {
        this.view = view;
        this.cameras = Objects.requireNonNull(cameras, "cameras");
        this.resolve = resolve;
    }

    void useFov(float normal, boolean keep) {
        normalFov = normal;
        keepFov = keep;
    }

    void clear() {
        sides.clear();
        lastSide = CameraSide.RIGHT;
    }

    @Override
    public boolean settled(Cue cue) {
        return sides.containsKey(cue);
    }

    @Override
    public CameraPose pose(Cue cue, Cue.CameraKey key) {
        Cue.Shot shot = key.shot();
        CameraStyle requested = cameras.get().resolve(shot.preset()).tuned(shot.tune());
        CameraStyle style = requested.placed();
        CameraScene scene = new CameraScene(body(shot.with()), body(shot.of()), view.aspect(), view.sight());
        float unzoomed = style.fov() == null ? normalFov : style.fov();
        float shown = key.fov() != null ? key.fov() : (float) CameraLens.zoomed(unzoomed, style.tune().zoom());
        CameraLens lens = keepFov ? CameraLens.plain(normalFov) : new CameraLens(unzoomed, shown);
        CameraSide side = sides.get(cue);
        if (side == null) {
            if (requested.view() != null && !requested.moves()) {
                CameraPresets.warnUnknown(requested.view(), CameraPresets.OVER_SHOULDER);
            }
            side = choose(style, scene, lens);
            sides.put(cue, side);
        }
        CameraFraming.Shot framed = CameraFraming.shot(style, side, scene, lens);
        if (framed == null) {
            framed = CameraFraming.shot(CameraStyle.of(CameraShape.FACE, style.tune()), side, scene, lens);
        }
        CameraPose pose = framed == null ? CameraPose.looking(scene.player().eye(), scene.npc().eye(), shown) : framed.pose();
        return pose.withFov(shown).rolled(key.roll() != null ? key.roll() : style.tune().roll());
    }

    private CameraSide choose(CameraStyle style, CameraScene scene, CameraLens lens) {
        CameraSide wanted = style.tune().side();
        boolean keepsSide = style.hasSides() && style.free() == null;
        CameraSide first = wanted != null ? wanted : keepsSide ? lastSide : CameraSide.RIGHT;
        if (!style.hasSides()) {
            return first;
        }
        CameraSide other = first == CameraSide.RIGHT ? CameraSide.LEFT : CameraSide.RIGHT;
        CameraSide found = !clear(style, first, scene, lens) && clear(style, other, scene, lens) ? other : first;
        if (keepsSide) {
            lastSide = found;
        }
        return found;
    }

    private static boolean clear(CameraStyle style, CameraSide side, CameraScene scene, CameraLens lens) {
        CameraFraming.Shot shot = CameraFraming.shot(style, side, scene, lens);
        return shot != null && shot.clear();
    }

    private CameraBody body(WireAnchor anchor) {
        boolean eyes = anchor.offset().equals(EYES);
        if (eyes && anchor.kind() == WireAnchor.Kind.PLAYER) {
            return view.playerBody();
        }
        if (eyes && anchor.kind() == WireAnchor.Kind.ENTITY) {
            return view.entityBody(anchor.entityId()).orElseGet(() -> CameraBody.at(resolve.apply(anchor)));
        }
        return CameraBody.at(resolve.apply(anchor));
    }
}
