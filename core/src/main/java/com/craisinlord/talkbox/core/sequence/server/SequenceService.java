package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.sequence.SequenceCategoryLoader;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.SkipRule;
import com.craisinlord.talkbox.core.sequence.net.SequenceEnd;
import com.craisinlord.talkbox.core.sequence.net.SequenceInput;
import com.craisinlord.talkbox.core.sequence.net.SequenceSkipRequest;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BooleanSupplier;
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
        SequencePlayer player;
        synchronized (this) {
            Timeline timeline = timelines.get(request.sequence());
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
            active.put(request.player(), player);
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

    public void onPlayerLeft(UUID player) {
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
