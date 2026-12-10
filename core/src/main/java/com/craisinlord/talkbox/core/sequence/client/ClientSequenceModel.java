package com.craisinlord.talkbox.core.sequence.client;

import com.craisinlord.talkbox.core.client.camera.CameraLibrary;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.present.effect.EffectMath;
import com.craisinlord.talkbox.core.sequence.Easing;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.SequenceCues;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceInput;
import com.craisinlord.talkbox.core.sequence.net.SequenceSkipRequest;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class ClientSequenceModel {
    public static final int SKIP_HOLD_MS = 1000;
    public static final int LETTERBOX_IN_MS = 500;
    public static final int LETTERBOX_OUT_MS = 700;
    public static final int MAX_CUES = 4096;

    private final CinematicView view;
    private final ClientSequenceOutbound outbound;
    private final LongSupplier clock;
    private final Supplier<ClientPreferences> prefs;
    private final CutsceneShots shots;
    private final List<Cue> cues = new ArrayList<>();
    private final List<Cue> camera = new ArrayList<>();
    private final Set<Integer> answered = new HashSet<>();
    private SequenceStart start;
    private long startMs;
    private CameraPose origin;
    private Cue originCue;
    private long skipHeldSince = -1;
    private boolean skipSent;

    public ClientSequenceModel(CinematicView view, ClientSequenceOutbound outbound, LongSupplier clock, Supplier<ClientPreferences> prefs) {
        this(view, outbound, clock, prefs, () -> CameraLibrary.EMPTY);
    }

    public ClientSequenceModel(CinematicView view, ClientSequenceOutbound outbound, LongSupplier clock, Supplier<ClientPreferences> prefs,
            Supplier<CameraLibrary> cameras) {
        this.view = Objects.requireNonNull(view, "view");
        this.outbound = Objects.requireNonNull(outbound, "outbound");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.prefs = prefs == null ? () -> ClientPreferences.DEFAULTS : prefs;
        this.shots = new CutsceneShots(view, cameras, this::resolve);
    }

    public boolean isActive() {
        return start != null;
    }

    public Optional<UUID> runId() {
        return start == null ? Optional.empty() : Optional.of(start.runId());
    }

    public Optional<SequenceStart> current() {
        return Optional.ofNullable(start);
    }

    public long elapsedMs() {
        return start == null ? 0 : clock.getAsLong() - startMs;
    }

    public void onStart(SequenceStart message) {
        if (start != null) {
            view.end(SequenceEnd.Reason.CANCELLED);
        }
        clear();
        start = message;
        startMs = clock.getAsLong();
        view.begin(message);
    }

    public boolean onCues(SequenceCues message) {
        if (start == null || !start.runId().equals(message.runId())) {
            return false;
        }
        for (Cue cue : message.cues()) {
            if (cues.size() >= MAX_CUES) {
                return false;
            }
            insert(cues, cue);
            if (cue.body() instanceof Cue.CameraKey || cue.body() instanceof Cue.CameraOrbit || cue.body() instanceof Cue.CameraRelease) {
                insert(camera, cue);
            }
        }
        return true;
    }

    public boolean onEnd(SequenceEnd message) {
        if (start == null || !start.runId().equals(message.runId())) {
            return false;
        }
        clear();
        view.end(message.reason());
        return true;
    }

    public void reset() {
        clear();
    }

    public void setSkipHeld(boolean held) {
        if (!held) {
            skipHeldSince = -1;
        } else if (skipHeldSince < 0) {
            skipHeldSince = clock.getAsLong();
        }
        updateSkip(clock.getAsLong());
    }

    public float skipProgress() {
        return start == null ? 0f : skipProgress(clock.getAsLong());
    }

    public boolean onAdvancePressed() {
        if (start == null) {
            return false;
        }
        CinematicFrame.SubtitleLine line = line(clock.getAsLong() - startMs);
        if (line == null || !line.awaitingInput()) {
            return false;
        }
        answered.add(line.barrier());
        outbound.send(new SequenceInput(start.runId(), line.barrier()));
        return true;
    }

    public CinematicFrame frame() {
        if (start == null) {
            return CinematicFrame.INACTIVE;
        }
        long now = clock.getAsLong();
        updateSkip(now);
        if (start == null) {
            return CinematicFrame.INACTIVE;
        }
        CinematicFrame frame = compute(now - startMs, now);
        view.present(frame);
        return frame;
    }

    private CinematicFrame compute(long t, long now) {
        ClientPreferences p = prefs.get();
        boolean reduceMotion = p.reduceMotion();
        Tween fade = new Tween(0);
        int fadeColor = 0x000000;
        Tween letterbox = new Tween(0);
        if (start.letterbox()) {
            letterbox.retarget(0, 0.0, start.letterboxSize(), LETTERBOX_IN_MS, Easing.EASE_OUT);
        }
        int flashColor = 0xFFFFFF;
        float flashAlpha = 0f;
        float shakeYaw = 0f;
        float shakePitch = 0f;
        CinematicFrame.TitleCard title = null;
        for (int i = 0; i < cues.size(); i++) {
            Cue cue = cues.get(i);
            if (cue.atMs() > t) {
                break;
            }
            Cue.Body body = cue.body();
            if (body instanceof Cue.Fade f) {
                fade.retarget(cue.atMs(), f.from() == null ? null : f.from().doubleValue(), f.to(), f.durationMs(), f.easing());
                fadeColor = f.color() & 0xFFFFFF;
            } else if (body instanceof Cue.Letterbox l) {
                letterbox.retarget(cue.atMs(), null, l.enabled() ? l.size() : 0, l.durationMs(), Easing.EASE_IN_OUT);
            } else if (body instanceof Cue.Flash flash && !reduceMotion && t < cue.endMs()) {
                float alpha = 1f - (float) ((t - cue.atMs()) / (double) Math.max(1, flash.durationMs()));
                if (alpha > flashAlpha) {
                    flashAlpha = alpha;
                    flashColor = flash.color() & 0xFFFFFF;
                }
            } else if (body instanceof Cue.Shake s && !reduceMotion && t < cue.endMs()) {
                float decay = 1f - (float) ((t - cue.atMs()) / (double) Math.max(1, s.durationMs()));
                long step = EffectMath.shakeStep(t);
                shakeYaw += s.amplitude() * decay * EffectMath.jitter(cue.atMs() * 31L + i, 0, step);
                shakePitch += s.amplitude() * decay * EffectMath.jitter(cue.atMs() * 31L + i, 1, step);
            } else if (body instanceof Cue.Title card && t < cue.endMs()) {
                title = new CinematicFrame.TitleCard(card.title(), card.subtitle(), titleAlpha(card, t - cue.atMs()));
            }
        }
        long release = finalRelease();
        if (release >= 0 && t >= release && !letterboxCueFrom(release)) {
            letterbox.retarget(release, null, 0, LETTERBOX_OUT_MS, Easing.EASE_IN_OUT);
        }
        CameraPose pose = camera(t, p);
        return new CinematicFrame(true, t, pose, fadeColor, clampUnit(fade.valueAt(t)), flashColor, clampUnit(flashAlpha),
                (float) Math.max(0, letterbox.valueAt(t)), shakeYaw, shakePitch, title, line(t), start.hideHud(), start.lockPlayer(),
                start.skippable(), skipProgress(now));
    }

    private long finalRelease() {
        if (camera.isEmpty() || !(camera.get(camera.size() - 1).body() instanceof Cue.CameraRelease)) {
            return -1;
        }
        return camera.get(camera.size() - 1).atMs();
    }

    private boolean letterboxCueFrom(long time) {
        for (Cue cue : cues) {
            if (cue.atMs() >= time && cue.body() instanceof Cue.Letterbox) {
                return true;
            }
        }
        return false;
    }

    private CameraPose camera(long t, ClientPreferences p) {
        int first = CameraSolver.activeRunStart(camera, t);
        if (first < 0) {
            origin = null;
            originCue = null;
            return null;
        }
        if (origin == null || originCue != camera.get(first)) {
            origin = view.currentCamera();
            originCue = camera.get(first);
        }
        shots.useFov(origin.hasFov() ? origin.fov() : view.normalFov(), p.disableFovChange());
        return CameraSolver.solve(camera, t, origin, this::resolve, shots::pose, p.disableCameraMotion(), p.disableFovChange(), p.reduceMotion(),
                view.normalFov());
    }

    private Vec3 resolve(WireAnchor anchor) {
        switch (anchor.kind()) {
            case WORLD:
                return anchor.offset();
            case PLAYER:
                return view.playerPosition().add(anchor.offset());
            default:
                return view.entityPosition(anchor.entityId()).orElseGet(view::playerPosition).add(anchor.offset());
        }
    }

    private CinematicFrame.SubtitleLine line(long t) {
        CinematicFrame.SubtitleLine result = null;
        for (Cue cue : cues) {
            if (cue.atMs() > t) {
                break;
            }
            if (cue.body() instanceof Cue.Line line) {
                boolean awaiting = line.waitsForInput() && !answered.contains(line.inputBarrier());
                if (awaiting || t < cue.endMs()) {
                    result = new CinematicFrame.SubtitleLine(line.speaker(), line.markup(), line.translateKey(), line.display(), cue.atMs(),
                            awaiting, line.inputBarrier());
                } else {
                    result = null;
                }
            }
        }
        return result;
    }

    static float titleAlpha(Cue.Title card, long local) {
        if (local < card.fadeInMs()) {
            return card.fadeInMs() <= 0 ? 1f : local / (float) card.fadeInMs();
        }
        long afterHold = local - card.fadeInMs() - card.holdMs();
        if (afterHold <= 0) {
            return 1f;
        }
        return card.fadeOutMs() <= 0 ? 0f : clampUnit(1f - afterHold / (float) card.fadeOutMs());
    }

    private float skipProgress(long now) {
        if (start == null || !start.skippable() || skipHeldSince < 0) {
            return 0f;
        }
        return clampUnit((now - skipHeldSince) / (float) SKIP_HOLD_MS);
    }

    private void updateSkip(long now) {
        if (start != null && !skipSent && skipProgress(now) >= 1f) {
            skipSent = true;
            outbound.send(new SequenceSkipRequest(start.runId()));
        }
    }

    private static void insert(List<Cue> list, Cue cue) {
        int index = list.size();
        while (index > 0 && list.get(index - 1).atMs() > cue.atMs()) {
            index--;
        }
        list.add(index, cue);
    }

    private static float clampUnit(double value) {
        return (float) Math.max(0, Math.min(1, value));
    }

    private void clear() {
        start = null;
        cues.clear();
        camera.clear();
        shots.clear();
        answered.clear();
        origin = null;
        originCue = null;
        skipHeldSince = -1;
        skipSent = false;
    }
}
