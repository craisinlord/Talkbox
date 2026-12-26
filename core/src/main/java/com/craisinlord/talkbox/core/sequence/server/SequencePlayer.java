package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.addon.AddonStep;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.MusicMode;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.Side;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.SequenceCues;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceMusic;
import com.craisinlord.talkbox.core.sequence.net.SequenceNetLimits;
import com.craisinlord.talkbox.core.sequence.net.SequenceStart;
import com.craisinlord.talkbox.core.sequence.timeline.Barrier;
import com.craisinlord.talkbox.core.sequence.timeline.TimePoint;
import com.craisinlord.talkbox.core.sequence.timeline.TimedStep;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class SequencePlayer {
    public static final int TICKS_PER_SECOND = 20;
    public static final int DEFAULT_LOOKAHEAD_TICKS = 40;
    public static final double MAX_SECONDS = 1800;
    public static final double MISSED_EVENT_SECONDS = 60;
    private static final double EPSILON = 1e-6;

    private final Timeline timeline;
    private final UUID runId;
    private final SequenceStartRequest request;
    private final boolean skippable;
    private final SequenceStage stage;
    private final SequenceOutput output;
    private final TbLog log;
    private final int lookaheadTicks;
    private final CueEncoder cues;
    private final double[] resolved;
    private final boolean[] done;
    private final boolean[] inputs;
    private final boolean[] events;
    private final Map<Integer, Move> moves = new LinkedHashMap<>();
    private final Map<Integer, TimedStep> running = new LinkedHashMap<>();
    private final Map<NpcHandle, String> posedBefore = new LinkedHashMap<>();
    private final Map<Integer, UUID> openDialogues = new LinkedHashMap<>();
    private final Set<Integer> alreadyRan = new HashSet<>();
    private Set<NpcHandle> leftAlone = Set.of();
    private SequenceDialogues dialogues = SequenceDialogues.NONE;
    private long tick;
    private boolean started;
    private SequenceOutcome outcome;

    private record Move(String participant, Vec3 target) {}

    public SequencePlayer(Timeline timeline, UUID runId, SequenceStartRequest request, boolean skippable, SequenceStage stage,
            SequenceOutput output, TbLog log, int lookaheadTicks) {
        this.timeline = Objects.requireNonNull(timeline, "timeline");
        this.runId = Objects.requireNonNull(runId, "runId");
        this.request = Objects.requireNonNull(request, "request");
        this.skippable = skippable;
        this.stage = Objects.requireNonNull(stage, "stage");
        this.output = Objects.requireNonNull(output, "output");
        this.log = log == null ? TbLog.SILENT : log;
        this.lookaheadTicks = Math.max(0, lookaheadTicks);
        this.cues = new CueEncoder(request.player(), request.cast(), stage, request.values(), this::warn, timeline.definition().actors().keySet());
        this.resolved = new double[timeline.barriers().size()];
        for (Barrier barrier : timeline.barriers()) {
            resolved[barrier.index()] = barrier.staticTime();
        }
        this.done = new boolean[timeline.steps().size()];
        this.inputs = new boolean[timeline.barriers().size()];
        this.events = new boolean[timeline.barriers().size()];
    }

    public UUID runId() {
        return runId;
    }

    public UUID player() {
        return request.player();
    }

    public UUID sessionId() {
        return request.sessionId();
    }

    public Timeline timeline() {
        return timeline;
    }

    public boolean skippable() {
        return skippable;
    }

    public long ticks() {
        return tick;
    }

    public double seconds() {
        return tick / (double) TICKS_PER_SECOND;
    }

    public boolean isFinished() {
        return outcome != null;
    }

    public Optional<SequenceOutcome> outcome() {
        return Optional.ofNullable(outcome);
    }

    public void start() {
        if (started) {
            throw new IllegalStateException("Sequence run " + runId + " already started");
        }
        started = true;
        SequenceDefinition definition = timeline.definition();
        output.send(request.player(), new SequenceStart(runId, request.sessionId(), timeline.id(),
                SequenceStart.flags(skippable, definition.lockPlayer(), definition.hideHud(), definition.letterbox()),
                (float) definition.letterboxSize()));
        if (definition.lockPlayer()) {
            stage.lockPlayer(request.player(), true);
        }
        if (definition.protectPlayer()) {
            stage.protectPlayer(request.player(), true);
        }
        process();
    }

    public void runWithoutPlaying() {
        if (started) {
            throw new IllegalStateException("Sequence run " + runId + " already started");
        }
        started = true;
        try {
            fastForward();
            finish(SequenceEnd.Reason.SKIPPED, "Cutscenes are turned off");
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + " failed", e);
            finish(SequenceEnd.Reason.ERROR, e.getClass().getSimpleName());
        }
    }

    public void tick() {
        if (!started || outcome != null) {
            return;
        }
        tick++;
        tickAddonSteps();
        process();
    }

    public boolean notifyEvent(TbId event) {
        if (outcome != null || event == null) {
            return false;
        }
        boolean matched = false;
        for (Barrier barrier : timeline.barriers()) {
            if (barrier.kind() == Barrier.Kind.EVENT && event.equals(barrier.event()) && (isArmed(barrier) || isNext(barrier))) {
                events[barrier.index()] = true;
                matched = true;
            }
        }
        if (matched) {
            process();
        }
        return matched;
    }

    public boolean input(int barrier) {
        if (outcome != null || barrier < 0 || barrier >= resolved.length) {
            return false;
        }
        Barrier target = timeline.barriers().get(barrier);
        if (target.kind() != Barrier.Kind.INPUT || !done[target.step()] || !Double.isNaN(resolved[barrier])) {
            return false;
        }
        inputs[barrier] = true;
        process();
        return true;
    }

    public void dialogues(SequenceDialogues value) {
        dialogues = Objects.requireNonNull(value, "value");
    }

    public synchronized boolean dialogueEnded(UUID session) {
        if (outcome != null || session == null) {
            return false;
        }
        return openDialogues.values().removeIf(session::equals);
    }

    public synchronized Optional<UUID> openDialogue() {
        return openDialogues.values().stream().findFirst();
    }

    void alreadyRan(int steps, Set<Integer> ran, Set<Integer> passed) {
        if (steps == timeline.steps().size()) {
            for (TimedStep step : timeline.steps()) {
                if (ran.contains(step.index()) && runsOnce(step)) {
                    alreadyRan.add(step.index());
                }
            }
            for (Barrier barrier : timeline.barriers()) {
                if (barrier.kind() == Barrier.Kind.EVENT && passed.contains(barrier.index())) {
                    events[barrier.index()] = true;
                }
            }
        }
    }

    public Set<Integer> passed() {
        Set<Integer> passed = new HashSet<>();
        for (Barrier barrier : timeline.barriers()) {
            if (barrier.kind() == Barrier.Kind.EVENT && (events[barrier.index()] || !Double.isNaN(resolved[barrier.index()]))) {
                passed.add(barrier.index());
            }
        }
        return passed;
    }

    private boolean missedEvent(Barrier barrier, double start) {
        if (alreadyRan.isEmpty() || barrier.kind() != Barrier.Kind.EVENT || barrier.hasTimeout() || start + MISSED_EVENT_SECONDS > now()) {
            return false;
        }
        warn("the wait for " + barrier.event() + " was given up: it may have happened while the player was away");
        return true;
    }

    public Set<Integer> ran() {
        Set<Integer> ran = new HashSet<>(alreadyRan);
        for (TimedStep step : timeline.steps()) {
            if (runsOnce(step) && done[step.index()] && !openDialogues.containsKey(step.index())) {
                ran.add(step.index());
            }
        }
        return ran;
    }

    private static boolean runsOnce(TimedStep step) {
        return step.action() instanceof StepAction.RunActions || step.action() instanceof StepAction.Dialogue;
    }

    public boolean skipsSafely() {
        if (!started || outcome != null || openDialogue().isPresent()) {
            return false;
        }
        boolean grants = false;
        for (TimedStep step : timeline.steps()) {
            if (done[step.index()] || alreadyRan.contains(step.index())) {
                continue;
            }
            if (step.action() instanceof StepAction.Dialogue) {
                return false;
            }
            grants |= step.action() instanceof StepAction.RunActions actions && actions.runOnSkip() || step.action() instanceof StepAction.Addon;
        }
        if (grants) {
            for (Barrier barrier : timeline.barriers()) {
                if (barrier.kind() == Barrier.Kind.EVENT && !barrier.hasTimeout() && Double.isNaN(resolved[barrier.index()])) {
                    return false;
                }
            }
        }
        return true;
    }

    Collection<NpcHandle> cast() {
        return request.cast().values();
    }

    void leaveAlone(Set<NpcHandle> npcs) {
        leftAlone = Set.copyOf(npcs);
    }

    private Optional<NpcHandle> movable(String alias) {
        return handle(alias).filter(npc -> !leftAlone.contains(npc));
    }

    public boolean skip() {
        return skippable && finishEarly("Skipped by player");
    }

    public boolean finishNow() {
        return finishEarly("Finished early");
    }

    private boolean finishEarly(String detail) {
        if (!started || outcome != null) {
            return false;
        }
        fastForward();
        finish(SequenceEnd.Reason.SKIPPED, detail);
        return true;
    }

    public void cancel(String detail) {
        if (outcome != null) {
            return;
        }
        for (Move move : moves.values()) {
            movable(move.participant()).ifPresent(stage::stopNpc);
        }
        finish(SequenceEnd.Reason.CANCELLED, detail);
    }

    private void process() {
        try {
            boolean changed = true;
            while (changed && outcome == null) {
                changed = resolveBarriers();
                changed |= executeDue();
            }
            if (outcome != null) {
                return;
            }
            sendCues();
            checkDone();
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + " failed", e);
            finish(SequenceEnd.Reason.ERROR, e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
        }
    }

    private double now() {
        return seconds();
    }

    private double time(TimePoint point) {
        if (point.fromStart()) {
            return point.offset();
        }
        double anchor = resolved[point.anchor()];
        return Double.isNaN(anchor) ? Double.NaN : anchor + point.offset();
    }

    private boolean isArmed(Barrier barrier) {
        double start = time(barrier.start());
        return Double.isNaN(resolved[barrier.index()]) && !Double.isNaN(start) && start <= now() + EPSILON;
    }

    private boolean isNext(Barrier barrier) {
        TimePoint start = barrier.start();
        if (start.fromStart() || start.offset() > EPSILON) {
            return false;
        }
        Barrier before = timeline.barriers().get(start.anchor());
        return isArmed(before) && !(before.kind() == Barrier.Kind.EVENT && barrier.event().equals(before.event()));
    }

    private boolean resolveBarriers() {
        boolean changed = false;
        for (Barrier barrier : timeline.barriers()) {
            if (!isArmed(barrier)) {
                continue;
            }
            double start = time(barrier.start());
            double at = Double.NaN;
            switch (barrier.kind()) {
                case EVENT:
                    at = events[barrier.index()] ? now() : Double.NaN;
                    break;
                case INPUT:
                    at = inputs[barrier.index()] ? now() : Double.NaN;
                    break;
                case ARRIVAL:
                    at = arrived(barrier) ? now() : Double.NaN;
                    break;
                case STEP:
                    at = addonFinished(barrier.step()) ? now() : Double.NaN;
                    break;
                case DIALOGUE:
                    at = dialogueFinished(barrier.step()) ? now() : Double.NaN;
                    break;
                default:
                    double latest = start;
                    for (int track : barrier.tracks()) {
                        double end = time(timeline.trackEnds().get(track));
                        latest = Double.isNaN(end) ? Double.NaN : Math.max(latest, end);
                    }
                    at = !Double.isNaN(latest) && latest <= now() + EPSILON ? latest : Double.NaN;
                    break;
            }
            if (Double.isNaN(at) && barrier.hasTimeout() && start + barrier.timeout() <= now() + EPSILON) {
                at = start + barrier.timeout();
                timedOut(barrier);
            } else if (Double.isNaN(at) && missedEvent(barrier, start)) {
                at = now();
            }
            if (!Double.isNaN(at)) {
                resolved[barrier.index()] = at;
                changed = true;
                if (barrier.kind() == Barrier.Kind.STEP) {
                    running.remove(barrier.step());
                }
            }
        }
        return changed;
    }

    private boolean arrived(Barrier barrier) {
        if (barrier.step() < 0 || !done[barrier.step()]) {
            return false;
        }
        Move move = moves.get(barrier.step());
        return move == null || handle(move.participant()).map(npc -> stage.hasArrived(npc, move.target())).orElse(true);
    }

    private boolean addonFinished(int step) {
        if (step < 0 || !done[step]) {
            return false;
        }
        TimedStep timed = running.get(step);
        return timed == null || AddonStep.isFinished(addon(timed), run(timed));
    }

    private synchronized boolean dialogueFinished(int step) {
        return step >= 0 && done[step] && !openDialogues.containsKey(step);
    }

    private void openDialogue(TimedStep step, TbId dialogue, String node, String speaker) {
        NpcHandle main = speaker == null ? null : request.cast().get(speaker);
        if (speaker != null && main == null) {
            warn("dialogue speaker '" + speaker + "' is not present; " + dialogue + " opens without a main NPC");
        }
        Optional<UUID> session;
        try {
            session = dialogues.open(request.player(), request.sessionId(), dialogue, node, main, request.cast());
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + ": dialogue " + dialogue + " failed to open", e);
            session = Optional.empty();
        }
        if (session.isEmpty()) {
            warn("dialogue " + dialogue + " did not open; the track goes on");
            return;
        }
        synchronized (this) {
            openDialogues.put(step.index(), session.get());
        }
    }

    private void closeDialogues() {
        List<UUID> open;
        synchronized (this) {
            open = new ArrayList<>(openDialogues.values());
            openDialogues.clear();
        }
        for (UUID session : open) {
            try {
                dialogues.close(request.player(), session);
            } catch (RuntimeException e) {
                log.error("Talkbox sequence " + timeline.id() + ": closing dialogue " + session + " failed", e);
            }
        }
    }

    private void timedOut(Barrier barrier) {
        TimedStep timed = barrier.kind() == Barrier.Kind.STEP ? running.remove(barrier.step()) : null;
        if (timed != null) {
            AddonStep.cancelled(addon(timed), run(timed));
        }
        if (barrier.kind() == Barrier.Kind.INPUT && timeline.steps().get(barrier.step()).action() instanceof StepAction.Line line) {
            clearLine(timeline.steps().get(barrier.step()), line, time(barrier.start()) + barrier.timeout());
        }
    }

    private void clearLine(TimedStep waiting, StepAction.Line line, double at) {
        double shown = time(waiting.start());
        for (TimedStep other : timeline.steps()) {
            if (!done[other.index()] || !(other.action() instanceof StepAction.Line)) {
                continue;
            }
            double start = time(other.start());
            if (start <= at && (start > shown || start == shown && other.index() > waiting.index())) {
                return;
            }
        }
        Cue empty = new Cue(SequenceNetLimits.clampTime(at), new Cue.Line(line.speaker(), "", null, line.display(), 0, TimedStep.NO_BARRIER));
        output.send(request.player(), new SequenceCues(runId, List.of(empty)));
    }

    private void startAddonStep(TimedStep step) {
        if (request.actions() == null) {
            warn(step.action().type() + " skipped: no action context for this run");
            return;
        }
        running.put(step.index(), step);
        boolean started = AddonStep.start(addon(step), run(step));
        if (!started || !step.hasBarrier() && step.duration() <= 0) {
            running.remove(step.index());
        }
    }

    private void tickAddonSteps() {
        for (TimedStep step : new ArrayList<>(running.values())) {
            if (outcome != null) {
                return;
            }
            boolean over = !step.hasBarrier() && time(step.start()) + step.duration() <= now() + EPSILON;
            if (!AddonStep.tick(addon(step), run(step)) || over) {
                running.remove(step.index());
            }
        }
    }

    private List<TimedStep> takeRunning() {
        List<TimedStep> steps = new ArrayList<>(running.values());
        running.clear();
        return steps;
    }

    private static StepAction.Addon addon(TimedStep step) {
        return (StepAction.Addon) step.action();
    }

    private AddonStep.Run run(TimedStep step) {
        double at = time(step.start());
        return new AddonStep.Run(runId, timeline.id(), request.actions(), Double.isNaN(at) ? 0 : Math.max(0, now() - at), request.cast(),
                anchor -> stage.playerPosition(request.player()) == null ? Optional.empty() : Optional.of(position(anchor)));
    }

    private boolean executeDue() {
        List<TimedStep> due = new ArrayList<>();
        for (TimedStep step : timeline.steps()) {
            if (done[step.index()] || step.side() != Side.SERVER) {
                continue;
            }
            double at = time(step.start());
            if (!Double.isNaN(at) && at <= now() + EPSILON) {
                due.add(step);
            }
        }
        if (due.isEmpty()) {
            return false;
        }
        due.sort(Comparator.comparingDouble((TimedStep s) -> time(s.start())).thenComparingInt(TimedStep::index));
        for (TimedStep step : due) {
            if (done[step.index()]) {
                continue;
            }
            done[step.index()] = true;
            if (alreadyRan.contains(step.index())) {
                continue;
            }
            ((StepAction.Server) step.action()).execute(new Running(step));
            if (outcome != null) {
                break;
            }
        }
        return true;
    }

    private final class Running implements StepRun {
        private final TimedStep step;

        private Running(TimedStep step) {
            this.step = step;
        }

        @Override
        public UUID player() {
            return request.player();
        }

        @Override
        public SequenceStage stage() {
            return stage;
        }

        @Override
        public Vec3 position(Anchor anchor) {
            return SequencePlayer.this.position(anchor);
        }

        @Override
        public Optional<NpcHandle> npc(String alias) {
            return movable(alias);
        }

        @Override
        public int ticks(double seconds) {
            return (int) Math.max(0, Math.min(Integer.MAX_VALUE, Math.round(seconds * TICKS_PER_SECOND)));
        }

        @Override
        public void moving(String alias, Vec3 target) {
            moves.put(step.index(), new Move(alias, target));
        }

        @Override
        public void dialogue(TbId dialogue, String node, String speaker) {
            openDialogue(step, dialogue, node, speaker);
        }

        @Override
        public void pose(NpcHandle npc, String pose) {
            posedBefore.computeIfAbsent(npc, key -> stage.npcPose(key).orElse(""));
            stage.poseNpc(npc, pose);
        }

        @Override
        public void music(MusicMode mode, TbId track, int fadeTicks, float volume) {
            output.send(request.player(), new SequenceMusic(runId, mode, track, fadeTicks, volume));
        }

        @Override
        public void actions(List<Action> actions) {
            runActions(actions);
        }

        @Override
        public void startAddon() {
            startAddonStep(step);
        }

        @Override
        public void skipAddon() {
            if (request.actions() != null) {
                AddonStep.skipped(addon(step), run(step));
            }
        }
    }

    private void runActions(List<Action> actions) {
        if (request.actions() == null) {
            warn("run_actions skipped: no action context for this run");
            return;
        }
        try {
            ActionRunner.Outcome result = ActionRunner.run(actions, request.actions());
            if (result instanceof ActionRunner.Outcome.Paused) {
                warn("run_actions cannot pause inside a sequence; the rest of that list was skipped");
            }
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + ": run_actions failed", e);
        }
    }

    private void sendCues() {
        double horizon = (tick + lookaheadTicks) / (double) TICKS_PER_SECOND;
        List<TimedStep> ready = new ArrayList<>();
        for (TimedStep step : timeline.steps()) {
            if (done[step.index()] || step.side() != Side.CLIENT) {
                continue;
            }
            double at = time(step.start());
            if (!Double.isNaN(at) && at <= horizon + EPSILON) {
                ready.add(step);
            }
        }
        if (ready.isEmpty()) {
            return;
        }
        ready.sort(Comparator.comparingDouble((TimedStep s) -> time(s.start())).thenComparingInt(TimedStep::index));
        List<Cue> batch = new ArrayList<>();
        for (TimedStep step : ready) {
            done[step.index()] = true;
            batch.add(cues.encode(step, (StepAction.Client) step.action(), time(step.start())));
        }
        for (SequenceCues message : SequenceCues.batches(runId, batch)) {
            output.send(request.player(), message);
        }
    }

    private void checkDone() {
        for (double time : resolved) {
            if (Double.isNaN(time)) {
                if (seconds() > MAX_SECONDS) {
                    finish(SequenceEnd.Reason.ERROR, "Sequence exceeded " + (int) MAX_SECONDS + " seconds without finishing");
                }
                return;
            }
        }
        for (boolean stepDone : done) {
            if (!stepDone) {
                return;
            }
        }
        double end = 0;
        for (TimePoint point : timeline.trackEnds()) {
            end = Math.max(end, time(point));
        }
        if (end <= now() + EPSILON) {
            finish(SequenceEnd.Reason.FINISHED, "");
        }
    }

    private void fastForward() {
        for (TimedStep step : takeRunning()) {
            AddonStep.skipped(addon(step), run(step));
        }
        Map<String, Move> last = new LinkedHashMap<>();
        moves.values().forEach(move -> last.put(move.participant(), move));
        for (Move move : last.values()) {
            skipping("skipped move of " + move.participant(), () -> movable(move.participant()).ifPresent(npc -> {
                if (!stage.hasArrived(npc, move.target())) {
                    stage.teleportNpc(npc, move.target());
                }
            }));
        }
        double[] order = new double[done.length];
        Arrays.fill(order, Double.MAX_VALUE);
        List<TimedStep> remaining = new ArrayList<>();
        for (TimedStep step : timeline.steps()) {
            if (!done[step.index()] && step.side() == Side.SERVER) {
                double at = time(step.start());
                order[step.index()] = Double.isNaN(at) ? Double.MAX_VALUE : at;
                remaining.add(step);
            }
        }
        remaining.sort(Comparator.comparingDouble((TimedStep s) -> order[s.index()]).thenComparingInt(TimedStep::index));
        for (TimedStep step : remaining) {
            if (done[step.index()]) {
                continue;
            }
            done[step.index()] = true;
            if (alreadyRan.contains(step.index())) {
                continue;
            }
            skipping("skipped " + step.action().type(), () -> ((StepAction.Server) step.action()).skip(new Running(step)));
        }
    }

    private void skipping(String what, Runnable body) {
        try {
            body.run();
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + ": " + what + " failed", e);
        }
    }

    private void finish(SequenceEnd.Reason reason, String detail) {
        if (outcome != null) {
            return;
        }
        outcome = new SequenceOutcome(runId, request.player(), request.sessionId(), timeline.id(), reason, detail, tick);
        closeDialogues();
        for (TimedStep step : takeRunning()) {
            AddonStep.cancelled(addon(step), run(step));
        }
        posedBefore.forEach((npc, pose) -> skipping("pose of " + npc.handle(), () -> stage.poseNpc(npc, pose)));
        posedBefore.clear();
        if (timeline.definition().lockPlayer()) {
            skipping("player lock", () -> stage.lockPlayer(request.player(), false));
        }
        if (timeline.definition().protectPlayer()) {
            skipping("player protection", () -> stage.protectPlayer(request.player(), false));
        }
        skipping("end message", () -> output.send(request.player(), new SequenceEnd(runId, reason)));
        try {
            request.onEnd().accept(outcome);
        } catch (RuntimeException e) {
            log.error("Talkbox sequence " + timeline.id() + ": completion callback failed", e);
        }
    }

    private Optional<NpcHandle> handle(String alias) {
        NpcHandle handle = request.cast().get(alias);
        if (handle == null && !timeline.definition().actors().containsKey(alias)) {
            warn("Participant '" + alias + "' is not present in this run");
        }
        return Optional.ofNullable(handle);
    }

    Vec3 position(Anchor anchor) {
        switch (anchor.kind()) {
            case WORLD:
                return anchor.offset();
            case PLAYER:
                return stage.playerPosition(request.player()).add(anchor.offset());
            case STRUCTURE:
            case PIECE:
                return cues.structurePoint(anchor);
            case SHIP:
                return SequenceActors.shipPoint(anchor, request.player(), stage, this::warn);
            default:
                NpcHandle handle = request.cast().get(anchor.participant());
                Optional<Vec3> base = handle == null ? Optional.empty() : stage.npcPosition(handle);
                return base.orElseGet(() -> stage.playerPosition(request.player())).add(anchor.offset());
        }
    }

    private void warn(String message) {
        log.warn("Talkbox sequence " + timeline.id() + ": " + message);
    }
}
