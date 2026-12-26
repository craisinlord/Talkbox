package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.sequence.SequenceCategoryLoader;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.SkipRule;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceInput;
import com.craisinlord.talkbox.core.sequence.net.SequenceSkipRequest;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import com.craisinlord.talkbox.core.sequence.timeline.TimelineCompiler;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class SequenceService {
    private final SequenceStage stage;
    private final SequenceOutput output;
    private final BooleanSupplier allowSkip;
    private final SequenceSeenStore seen;
    private final TbLog log;
    private final Supplier<UUID> ids;
    private final int lookaheadTicks;
    private final Map<UUID, SequencePlayer> active = new LinkedHashMap<>();
    private Map<TbId, Timeline> timelines = Map.of();
    private BooleanSupplier playable = () -> true;
    private SequenceObserver observer = SequenceObserver.NONE;
    private SequenceDialogues dialogues = SequenceDialogues.NONE;

    public SequenceService(SequenceStage stage, SequenceOutput output, BooleanSupplier allowSkip, SequenceSeenStore seen, TbLog log,
            Supplier<UUID> ids, int lookaheadTicks) {
        this.stage = Objects.requireNonNull(stage, "stage");
        this.output = Objects.requireNonNull(output, "output");
        this.allowSkip = allowSkip == null ? () -> true : allowSkip;
        this.seen = seen == null ? SequenceSeenStore.NONE : seen;
        this.log = log == null ? TbLog.SILENT : log;
        this.ids = ids == null ? UUID::randomUUID : ids;
        this.lookaheadTicks = lookaheadTicks;
    }

    public SequenceService(SequenceStage stage, SequenceOutput output, BooleanSupplier allowSkip, SequenceSeenStore seen, TbLog log) {
        this(stage, output, allowSkip, seen, log, null, SequencePlayer.DEFAULT_LOOKAHEAD_TICKS);
    }

    public void playable(BooleanSupplier value) {
        playable = Objects.requireNonNull(value, "value");
    }

    public void observer(SequenceObserver value) {
        observer = Objects.requireNonNull(value, "value");
    }

    public void dialogues(SequenceDialogues value) {
        dialogues = Objects.requireNonNull(value, "value");
    }

    public boolean dialogueEnded(UUID player, UUID session) {
        return active(player).map(run -> run.dialogueEnded(session)).orElse(false);
    }

    public void reload(ContentSet content) {
        reload(SequenceCategoryLoader.compileAll(content));
    }

    public synchronized void reload(Map<TbId, Timeline> compiled) {
        timelines = Map.copyOf(compiled);
    }

    public synchronized int playing() {
        return active.size();
    }

    public int finishChanged(Predicate<TbId> changed) {
        List<SequencePlayer> players;
        synchronized (this) {
            players = new ArrayList<>(active.values());
        }
        int kept = 0;
        for (SequencePlayer player : players) {
            if (!changed.test(player.timeline().id())) {
                kept++;
            } else if (!player.finishNow()) {
                player.cancel("Sequence changed");
            }
        }
        return kept;
    }

    public synchronized Optional<Timeline> timeline(TbId id) {
        return Optional.ofNullable(timelines.get(id));
    }

    public synchronized boolean exists(TbId id) {
        return timelines.containsKey(id);
    }

    public synchronized Optional<SequencePlayer> active(UUID player) {
        return Optional.ofNullable(active.get(player));
    }

    public synchronized boolean isPlaying(UUID player) {
        return active.containsKey(player);
    }

    public Optional<UUID> start(SequenceStartRequest request) {
        return start(request, null);
    }

    public Optional<UUID> startAgain(SequenceStartRequest request, int steps, Set<Integer> ran, Set<Integer> passed) {
        return start(request, null, player -> player.alreadyRan(steps, ran, passed));
    }

    public Optional<UUID> startFrom(SequenceStartRequest request, String track, int step) {
        Timeline source;
        synchronized (this) {
            source = timelines.get(request.sequence());
        }
        if (source == null) return Optional.empty();
        int trackIndex = source.definition().trackIndex(track);
        if (trackIndex < 0 || step < 0 || step >= source.definition().tracks().get(trackIndex).steps().size()) return Optional.empty();
        var definition = source.definition();
        double cut = startTimes(definition.tracks().get(trackIndex).steps())[step];
        List<com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track> tracks = new ArrayList<>();
        for (int t = 0; t < definition.tracks().size(); t++) {
            var original = definition.tracks().get(t);
            double[] starts = startTimes(original.steps());
            int from = 0;
            if (t == trackIndex) {
                from = step;
            } else {
                while (from < starts.length && starts[from] < cut) from++;
            }
            List<com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step> steps = new ArrayList<>();
            StepAction camera = null;
            StepAction fade = null;
            StepAction letterbox = null;
            for (int i = 0; i < from; i++) {
                StepAction action = original.steps().get(i).action();
                if (action instanceof StepAction.CameraKey) camera = action;
                if (action instanceof StepAction.Fade) fade = action;
                if (action instanceof StepAction.Letterbox) letterbox = action;
            }
            if (camera != null) steps.add(stateStep(camera));
            if (fade != null) steps.add(stateStep(fade));
            if (letterbox != null) steps.add(stateStep(letterbox));
            for (int i = from; i < original.steps().size(); i++) {
                var current = original.steps().get(i);
                Double at = current.at();
                if (i == from) at = Math.max(0, starts[i] - cut);
                else if (at != null) at = Math.max(0, at - cut);
                steps.add(new com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step(at, current.async(), current.action()));
            }
            tracks.add(new com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track(original.name(), steps));
        }
        var trimmed = new com.craisinlord.talkbox.core.sequence.SequenceDefinition(definition.id(), definition.skip(), definition.lockPlayer(),
                definition.hideHud(), definition.letterbox(), definition.letterboxSize(), definition.participants(), tracks, definition.actors(),
                definition.protectPlayer());
        return start(request, TimelineCompiler.compile(trimmed));
    }

    private static double[] startTimes(List<com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step> steps) {
        double[] starts = new double[steps.size()];
        double cursor = 0;
        for (int i = 0; i < steps.size(); i++) {
            var step = steps.get(i);
            starts[i] = step.at() != null ? step.at() : cursor;
            if (!step.async()) cursor = starts[i] + Math.max(0, step.action().duration());
        }
        return starts;
    }

    private static com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step stateStep(StepAction action) {
        StepAction state = action;
        if (action instanceof StepAction.CameraKey key) {
            state = new StepAction.CameraKey(key.position(), key.shot(), key.lookAt(), key.yaw(), key.pitch(), key.fov(), key.roll(), 0,
                    key.easing(), key.path());
        } else if (action instanceof StepAction.Fade fade) {
            state = new StepAction.Fade(fade.color(), fade.to(), fade.to(), 0, fade.easing());
        } else if (action instanceof StepAction.Letterbox box) {
            state = new StepAction.Letterbox(box.enabled(), box.size(), 0);
        }
        return new com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step(0.0, true, state);
    }

    private Optional<UUID> start(SequenceStartRequest request, Timeline override) {
        return start(request, override, player -> {});
    }

    private Optional<UUID> start(SequenceStartRequest request, Timeline override, Consumer<SequencePlayer> setup) {
        SequencePlayer player;
        synchronized (this) {
            Timeline timeline = override == null ? timelines.get(request.sequence()) : override;
            if (timeline == null) {
                log.warn("Talkbox: unknown sequence '" + request.sequence() + "'");
                return Optional.empty();
            }
            SequencePlayer previous = active.remove(request.player());
            if (previous != null) {
                previous.cancel("Replaced by sequence " + request.sequence());
            }
            UUID runId = ids.get();
            SequenceStartRequest tracked = request.withCallback(outcome -> {
                completed(outcome);
                observer.ended(outcome);
                request.onEnd().accept(outcome);
            });
            player = new SequencePlayer(timeline, runId, tracked, skippable(request.player(), timeline), stage, output, log, lookaheadTicks);
            player.dialogues(dialogues);
            setup.accept(player);
            SequencePlayer displaced = active.put(request.player(), player);
            if (displaced != null) {
                displaced.cancel("Replaced by sequence " + request.sequence());
            }
        }
        observer.started(player);
        if (player.isFinished()) {
            return Optional.of(player.runId());
        }
        if (playable.getAsBoolean()) {
            player.start();
        } else {
            player.runWithoutPlaying();
        }
        return Optional.of(player.runId());
    }

    private boolean skippable(UUID player, Timeline timeline) {
        if (!allowSkip.getAsBoolean()) {
            return false;
        }
        SkipRule rule = timeline.definition().skip();
        return rule == SkipRule.ALWAYS || rule == SkipRule.AFTER_SEEN && seen.hasSeen(player, timeline.id());
    }

    private synchronized void completed(SequenceOutcome outcome) {
        SequencePlayer current = active.get(outcome.player());
        if (current != null && current.runId().equals(outcome.runId())) {
            active.remove(outcome.player());
        }
        if (outcome.completed()) {
            seen.markSeen(outcome.player(), outcome.sequence());
        }
    }

    public void tick() {
        List<SequencePlayer> players;
        synchronized (this) {
            players = new ArrayList<>(active.values());
        }
        for (SequencePlayer player : players) {
            player.tick();
        }
    }

    public boolean onSkipRequest(UUID sender, SequenceSkipRequest request) {
        SequencePlayer player = matching(sender, request.runId());
        return player != null && player.skip();
    }

    public boolean onInput(UUID sender, SequenceInput input) {
        SequencePlayer player = matching(sender, input.runId());
        return player != null && player.input(input.barrier());
    }

    public boolean notifyEvent(UUID player, TbId event) {
        SequencePlayer run = active(player).orElse(null);
        return run != null && run.notifyEvent(event);
    }

    public boolean finishNow(UUID player) {
        SequencePlayer run = active(player).orElse(null);
        return run != null && run.finishNow();
    }

    public boolean cancel(UUID player, String detail) {
        SequencePlayer run = active(player).orElse(null);
        if (run == null) {
            return false;
        }
        run.cancel(detail);
        return true;
    }

    public boolean cancelSession(UUID sessionId, String detail) {
        List<SequencePlayer> players;
        synchronized (this) {
            players = new ArrayList<>(active.values());
        }
        boolean any = false;
        for (SequencePlayer player : players) {
            if (player.outcome().isEmpty() && sessionId.equals(sessionOf(player))) {
                player.cancel(detail);
                any = true;
            }
        }
        return any;
    }

    public boolean finishLeaving(UUID player) {
        SequencePlayer run = active(player).orElse(null);
        if (run == null) {
            return false;
        }
        run.leaveAlone(sharedNpcs(run));
        return run.finishNow();
    }

    private synchronized Set<NpcHandle> sharedNpcs(SequencePlayer run) {
        Set<NpcHandle> shared = new HashSet<>();
        for (SequencePlayer other : active.values()) {
            if (other != run) {
                shared.addAll(other.cast());
            }
        }
        shared.retainAll(run.cast());
        return shared;
    }

    public void onPlayerLeft(UUID player) {
        active(player).ifPresent(run -> run.leaveAlone(sharedNpcs(run)));
        cancel(player, "Player left");
    }

    public void shutdown() {
        List<SequencePlayer> players;
        synchronized (this) {
            players = new ArrayList<>(active.values());
        }
        for (SequencePlayer player : players) {
            player.cancel("Server stopping");
        }
    }

    private UUID sessionOf(SequencePlayer player) {
        return player.sessionId();
    }

    private synchronized SequencePlayer matching(UUID sender, UUID runId) {
        SequencePlayer player = active.get(sender);
        if (player == null || !player.runId().equals(runId)) {
            return null;
        }
        return player;
    }

    public static boolean resumesConversation(SequenceOutcome outcome) {
        return outcome.sessionId() != null && outcome.reason() != SequenceEnd.Reason.CANCELLED;
    }
}
