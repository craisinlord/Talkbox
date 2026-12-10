package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.ability.SpellCast;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.sequence.SequenceStep;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.CameraPath;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.LineDisplay;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.MusicMode;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.Side;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.SequenceNetLimits;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import com.craisinlord.talkbox.core.sequence.server.CueContext;
import com.craisinlord.talkbox.core.sequence.server.StepRun;
import com.craisinlord.talkbox.core.sequence.timeline.Barrier;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public sealed interface StepAction {
    String type();

    Side side();

    double duration();

    Optional<Pause> pause();

    void references(References out);

    default boolean opensBarrier() {
        return pause().isPresent();
    }

    interface References {
        void participant(String alias);

        void anchor(Anchor anchor);
    }

    record Pause(Barrier.Kind kind, double timeout, TbId event, List<String> tracks) {
        public Pause {
            Objects.requireNonNull(kind, "kind");
            tracks = List.copyOf(tracks);
        }

        static Optional<Pause> until(Barrier.Kind kind, double timeout) {
            return Optional.of(new Pause(kind, timeout, null, List.of()));
        }
    }

    sealed interface Client extends StepAction {
        Cue.Body cue(CueContext context);

        @Override
        default Side side() {
            return Side.CLIENT;
        }
    }

    sealed interface Server extends StepAction {
        void execute(StepRun run);

        void skip(StepRun run);

        @Override
        default Side side() {
            return Side.SERVER;
        }
    }

    sealed interface Control extends StepAction {
        @Override
        default Side side() {
            return Side.CONTROL;
        }
    }

    private static int ms(double seconds) {
        return SequenceNetLimits.clampDuration(seconds);
    }

    private static Float number(Double value) {
        return value == null ? null : value.floatValue();
    }

    record Shot(TbId preset, Anchor of, Anchor with, CameraTune tune) {
        public Shot {
            Objects.requireNonNull(preset, "preset");
            Objects.requireNonNull(of, "of");
            Objects.requireNonNull(with, "with");
            Objects.requireNonNull(tune, "tune");
        }
    }

    record CameraKey(Anchor position, Shot shot, Anchor lookAt, Double yaw, Double pitch, Double fov, Double roll, double duration, Easing easing,
            CameraPath path) implements Client {
        public CameraKey {
            if ((position == null) == (shot == null)) {
                throw new IllegalArgumentException("A camera key needs a position or a shot");
            }
            easing = easing == null ? Easing.EASE_IN_OUT : easing;
            path = path == null ? CameraPath.SPLINE : path;
        }

        public String type() {
            return StepType.CAMERA_KEY.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.anchor(position);
            out.anchor(lookAt);
            if (shot != null) {
                out.anchor(shot.of());
                out.anchor(shot.with());
            }
        }

        public Cue.Body cue(CueContext context) {
            Cue.Shot framed = shot == null ? null
                    : new Cue.Shot(shot.preset(), context.anchor(shot.of()), context.anchor(shot.with()), shot.tune());
            return new Cue.CameraKey(position == null ? null : context.anchor(position), framed, lookAt == null ? null : context.anchor(lookAt),
                    number(yaw), number(pitch), number(fov), number(roll), ms(duration), easing, path);
        }
    }

    record CameraOrbit(Anchor around, double radiusX, double radiusZ, double from, double to, double heightFrom, double heightTo, Anchor lookAt,
            Double fov, double duration, Easing easing) implements Client {
        public CameraOrbit {
            Objects.requireNonNull(around, "around");
            easing = easing == null ? Easing.EASE_IN_OUT : easing;
        }

        public String type() {
            return StepType.CAMERA_ORBIT.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.anchor(around);
            out.anchor(lookAt);
        }

        public Cue.Body cue(CueContext context) {
            WireAnchor center = context.anchor(around);
            Vec3 axisX = context.anchor(shifted(radiusX, 0)).offset().subtract(center.offset());
            Vec3 axisZ = context.anchor(shifted(0, radiusZ)).offset().subtract(center.offset());
            return new Cue.CameraOrbit(center, axisX, axisZ, (float) from, (float) to, (float) heightFrom, (float) heightTo,
                    lookAt == null ? null : context.anchor(lookAt), number(fov), ms(duration), easing);
        }

        private Anchor shifted(double x, double z) {
            return new Anchor(around.kind(), around.participant(), around.offset().add(new Vec3(x, 0, z)), around.structure(), around.scale());
        }
    }

    record CameraRelease() implements Client {
        public String type() {
            return StepType.CAMERA_RELEASE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            return new Cue.CameraRelease();
        }
    }

    record Fade(int color, Double from, double to, double duration, Easing easing) implements Client {
        public Fade {
            easing = easing == null ? Easing.LINEAR : easing;
        }

        public String type() {
            return StepType.FADE.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            return new Cue.Fade(color, number(from), (float) to, ms(duration), easing);
        }
    }

    record Flash(int color, double duration) implements Client {
        public String type() {
            return StepType.FLASH.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            return new Cue.Flash(color, ms(duration));
        }
    }

    record Shake(double amplitude, double duration) implements Client {
        public String type() {
            return StepType.SHAKE.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            return new Cue.Shake((float) amplitude, ms(duration));
        }
    }

    record Title(TextSource title, TextSource subtitle, double fadeIn, double hold, double fadeOut) implements Client {
        public Title {
            title = title == null ? TextSource.EMPTY : title;
            subtitle = subtitle == null ? TextSource.EMPTY : subtitle;
        }

        public String type() {
            return StepType.TITLE.key();
        }

        public double duration() {
            return fadeIn + hold + fadeOut;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            TextPacker packer = context.texts();
            return new Cue.Title(packer.pack(title), packer.pack(subtitle), ms(fadeIn), ms(hold), ms(fadeOut), title.localized().key(),
                    subtitle.localized().key(), packer.values());
        }
    }

    record Letterbox(boolean enabled, double size, double duration) implements Client {
        public String type() {
            return StepType.LETTERBOX.key();
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            return new Cue.Letterbox(enabled, (float) size, ms(duration));
        }
    }

    record Line(TbId speaker, TextSource source, LineDisplay display, double duration, boolean waitForInput, double timeout) implements Client {
        public Line {
            Objects.requireNonNull(speaker, "speaker");
            source = source == null ? TextSource.EMPTY : source;
            display = display == null ? LineDisplay.SUBTITLE : display;
        }

        public String type() {
            return StepType.LINE.key();
        }

        public String text() {
            return SequenceParser.written(source);
        }

        public String translateKey() {
            return source.localized().key();
        }

        public Optional<Pause> pause() {
            return waitForInput ? Pause.until(Barrier.Kind.INPUT, timeout) : Optional.empty();
        }

        public void references(References out) {}

        public Cue.Body cue(CueContext context) {
            TextPacker packer = context.texts();
            return new Cue.Line(speaker, packer.pack(source), translateKey(), display, ms(duration), waitForInput ? context.barrier() : -1,
                    packer.values());
        }
    }

    record NpcMove(String participant, Anchor to, double speed, boolean waitArrival, double timeout) implements Server {
        public NpcMove {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(to, "to");
        }

        public String type() {
            return StepType.NPC_MOVE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return waitArrival ? Pause.until(Barrier.Kind.ARRIVAL, timeout) : Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(to);
        }

        public void execute(StepRun run) {
            Vec3 target = run.position(to);
            run.moving(participant, target);
            run.npc(participant).ifPresent(npc -> run.stage().moveNpc(npc, target, speed));
        }

        public void skip(StepRun run) {
            Vec3 target = run.position(to);
            run.npc(participant).ifPresent(npc -> run.stage().teleportNpc(npc, target));
        }
    }

    record NpcLook(String participant, Anchor at) implements Server {
        public NpcLook {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(at, "at");
        }

        public String type() {
            return StepType.NPC_LOOK.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(at);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.stage().lookNpc(npc, run.position(at)));
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }

    record NpcGesture(String participant, String gesture, double seconds) implements Server {
        public NpcGesture {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(gesture, "gesture");
        }

        public String type() {
            return StepType.NPC_GESTURE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.stage().gesture(npc, gesture, GestureCatalog.ticks(seconds)));
        }

        public void skip(StepRun run) {}
    }

    record Dialogue(TbId dialogue, String node, String speaker) implements Server {
        public Dialogue {
            Objects.requireNonNull(dialogue, "dialogue");
        }

        public String type() {
            return StepType.DIALOGUE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Pause.until(Barrier.Kind.DIALOGUE, 0);
        }

        public void references(References out) {
            if (speaker != null) {
                out.participant(speaker);
            }
        }

        public void execute(StepRun run) {
            run.dialogue(dialogue, node, speaker);
        }

        public void skip(StepRun run) {}
    }

    record NpcPose(String participant, String pose) implements Server {
        public NpcPose {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(pose, "pose");
        }

        public String type() {
            return StepType.NPC_POSE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.pose(npc, pose));
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }

    record NpcEmote(String participant, String emote, double seconds) implements Server {
        public NpcEmote {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(emote, "emote");
        }

        public String type() {
            return StepType.NPC_EMOTE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.stage().emote(npc, emote, run.ticks(seconds)));
        }

        public void skip(StepRun run) {}
    }

    record Particles(TbId particle, Anchor at, int count, Vec3 spread, double speed) implements Server {
        public Particles {
            Objects.requireNonNull(particle, "particle");
            Objects.requireNonNull(at, "at");
            spread = spread == null ? Vec3.ZERO : spread;
        }

        public String type() {
            return StepType.PARTICLES.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.anchor(at);
        }

        public void execute(StepRun run) {
            run.stage().particles(run.player(), particle, run.position(at), count, spread, speed);
        }

        public void skip(StepRun run) {}
    }

    record Sound(TbId sound, Anchor at, float volume, float pitch) implements Server {
        public Sound {
            Objects.requireNonNull(sound, "sound");
            at = at == null ? Anchor.player(Vec3.ZERO) : at;
        }

        public String type() {
            return StepType.SOUND.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.anchor(at);
        }

        public void execute(StepRun run) {
            run.stage().sound(run.player(), sound, run.position(at), volume, pitch);
        }

        public void skip(StepRun run) {}
    }

    record Music(MusicMode mode, TbId track, double fade, float volume) implements Server {
        public Music {
            Objects.requireNonNull(mode, "mode");
        }

        public String type() {
            return StepType.MUSIC.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public void execute(StepRun run) {
            run.music(mode, track, run.ticks(fade), volume);
        }

        public void skip(StepRun run) {}
    }

    record RunActions(List<Action> actions, boolean runOnSkip) implements Server {
        public RunActions {
            actions = List.copyOf(actions);
        }

        public String type() {
            return StepType.RUN_ACTIONS.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public void execute(StepRun run) {
            run.actions(actions);
        }

        public void skip(StepRun run) {
            if (runOnSkip) {
                run.actions(actions);
            }
        }
    }

    record Addon(TbId kind, SequenceStep logic, double duration, boolean waits, double timeout, Map<String, String> participants,
            Map<String, Anchor> positions) implements Server {
        public Addon {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(logic, "logic");
            participants = Map.copyOf(participants);
            positions = Map.copyOf(positions);
        }

        public String type() {
            return kind.toString();
        }

        public Optional<Pause> pause() {
            return waits ? Pause.until(Barrier.Kind.STEP, timeout) : Optional.empty();
        }

        public void references(References out) {
            participants.values().forEach(out::participant);
            positions.values().forEach(out::anchor);
        }

        public void execute(StepRun run) {
            run.startAddon();
        }

        public void skip(StepRun run) {
            run.skipAddon();
        }
    }

    record Wait(double seconds, TbId event, double timeout) implements Control {
        public String type() {
            return StepType.WAIT.key();
        }

        public double duration() {
            return event == null ? seconds : 0;
        }

        public Optional<Pause> pause() {
            return event == null ? Optional.empty() : Optional.of(new Pause(Barrier.Kind.EVENT, timeout, event, List.of()));
        }

        public void references(References out) {}
    }

    record WaitForTracks(List<String> tracks) implements Control {
        public WaitForTracks {
            tracks = List.copyOf(tracks);
        }

        public String type() {
            return StepType.WAIT_FOR_TRACKS.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.of(new Pause(Barrier.Kind.TRACKS, 0, null, tracks));
        }

        public void references(References out) {}
    }
    record NpcMount(String participant, MountSpec mount) implements Server {
        public NpcMount {
            Objects.requireNonNull(participant, "participant");
        }

        public String type() {
            return StepType.NPC_MOUNT.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.stage().mountNpc(npc, mount));
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }

    record NpcDismount(String participant, boolean removeMount) implements Server {
        public NpcDismount {
            Objects.requireNonNull(participant, "participant");
        }

        public String type() {
            return StepType.NPC_DISMOUNT.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
        }

        public void execute(StepRun run) {
            run.npc(participant).ifPresent(npc -> run.stage().dismountNpc(npc, removeMount));
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }

    record NpcFly(String participant, Anchor to, double speed, boolean land, boolean waitArrival, double timeout) implements Server {
        public NpcFly {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(to, "to");
        }

        public String type() {
            return StepType.NPC_FLY.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return waitArrival ? Pause.until(Barrier.Kind.ARRIVAL, timeout) : Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(to);
        }

        public void execute(StepRun run) {
            Vec3 target = run.position(to);
            run.npc(participant).ifPresent(npc -> {
                if (run.stage().flyNpc(npc, target, speed, land)) {
                    run.moving(participant, target);
                }
            });
        }

        public void skip(StepRun run) {
            Vec3 target = run.position(to);
            run.npc(participant).ifPresent(npc -> {
                run.stage().teleportNpc(npc, target);
                if (land) {
                    run.stage().flyNpc(npc, target, speed, true);
                }
            });
        }
    }

    record NpcCircle(String participant, Anchor around, double radius, double height, double seconds, double speed) implements Server {
        public NpcCircle {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(around, "around");
        }

        public String type() {
            return StepType.NPC_CIRCLE.key();
        }

        public double duration() {
            return seconds;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(around);
        }

        public void execute(StepRun run) {
            Vec3 center = run.position(around);
            run.npc(participant).ifPresent(npc -> run.stage().circleNpc(npc, center, radius, height, run.ticks(seconds), speed));
        }

        public void skip(StepRun run) {}
    }

    record NpcCast(String participant, SpellCast cast, Anchor target, boolean cosmetic) implements Server {
        public NpcCast {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(cast, "cast");
            Objects.requireNonNull(target, "target");
        }

        public String type() {
            return StepType.NPC_CAST.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(target);
        }

        public void execute(StepRun run) {
            Vec3 at = run.position(target);
            Optional<NpcHandle> victim = target.kind() == Anchor.Kind.PARTICIPANT ? run.npc(target.participant()) : Optional.empty();
            UUID player = target.kind() == Anchor.Kind.PLAYER ? run.player() : null;
            run.npc(participant).ifPresent(npc -> run.stage().castSpell(npc, cast, at, victim, player, cosmetic));
        }

        public void skip(StepRun run) {}
    }

    record NpcPilot(String participant, Anchor to, PilotOrder order, boolean waitArrival, double timeout) implements Server {
        public NpcPilot {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(to, "to");
            Objects.requireNonNull(order, "order");
        }

        public String type() {
            return StepType.NPC_PILOT.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return waitArrival ? Pause.until(Barrier.Kind.ARRIVAL, timeout) : Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(to);
        }

        public void execute(StepRun run) {
            Vec3 target = run.position(to);
            run.npc(participant).ifPresent(npc -> {
                if (run.stage().pilotNpc(npc, target, order, false)) {
                    run.moving(participant, target);
                }
            });
        }

        public void skip(StepRun run) {
            Vec3 target = run.position(to);
            run.npc(participant).ifPresent(npc -> run.stage().pilotNpc(npc, target, order, true));
        }
    }

    record ShipAssemble(String piece, String ship) implements Server {
        public ShipAssemble {
            Objects.requireNonNull(ship, "ship");
        }

        public String type() {
            return StepType.SHIP_ASSEMBLE.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {}

        public void execute(StepRun run) {
            run.stage().assembleShip(run.player(), piece, ship);
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }

    record NpcBoard(String participant, Anchor near, double radius) implements Server {
        public NpcBoard {
            Objects.requireNonNull(participant, "participant");
            Objects.requireNonNull(near, "near");
        }

        public String type() {
            return StepType.NPC_BOARD.key();
        }

        public double duration() {
            return 0;
        }

        public Optional<Pause> pause() {
            return Optional.empty();
        }

        public void references(References out) {
            out.participant(participant);
            out.anchor(near);
        }

        public void execute(StepRun run) {
            Vec3 at = run.position(near);
            run.npc(participant).ifPresent(npc -> run.stage().boardNpc(npc, at, radius));
        }

        public void skip(StepRun run) {
            execute(run);
        }
    }
}
