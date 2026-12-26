package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.trigger.server.TriggerMemory;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.net.message.CloseReason;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.BooleanSupplier;

final class StartQueue implements ServerService {
    // half a sec after a convo ends so a trigger doesnt instantly pop the next one in ur face
    static final int GRACE_TICKS = 10;
    static final int CALM_TICKS = 100;
    static final int MAX_PER_PLAYER = 8;
    static final int DEFAULT_EXPIRE_TICKS = 600;

    enum BusyPolicy { QUEUE, SKIP, INTERRUPT }

    enum Outcome { LAUNCHED, QUEUED, SKIPPED, FAILED }

    sealed interface NpcRef {
        record Handle(NpcHandle handle) implements NpcRef {
            public Handle {
                Objects.requireNonNull(handle, "handle");
            }
        }

        record ById(TbId npc) implements NpcRef {
            public ById {
                Objects.requireNonNull(npc, "npc");
            }
        }
    }

    sealed interface Launch {
        record Dialogue(TbId dialogue, String node, NpcRef npc, TbId speaker, String itemHandle, TriggerKind trigger) implements Launch {
            public Dialogue {
                Objects.requireNonNull(dialogue, "dialogue");
                trigger = trigger == null ? TriggerKind.API : trigger;
            }

            public Dialogue(TbId dialogue, String node, NpcRef npc, TbId speaker, TriggerKind trigger) {
                this(dialogue, node, npc, speaker, null, trigger);
            }
        }

        record Sequence(TbId sequence) implements Launch {
            public Sequence {
                Objects.requireNonNull(sequence, "sequence");
            }
        }

        record Actions(List<Action> actions, NpcHandle npc) implements Launch {
            public Actions {
                actions = List.copyOf(actions);
            }
        }
    }

    record StartJob(UUID player, String source, int priority, BusyPolicy policy, long expiresAtTick, BooleanSupplier stillValid, Launch launch,
            Runnable onLaunched, Runnable beforeLaunch, Runnable onBegin, Runnable onEnd, long calmUntilTick) {
        StartJob {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(launch, "launch");
            source = source == null ? "" : source;
            policy = policy == null ? BusyPolicy.QUEUE : policy;
            stillValid = stillValid == null ? () -> true : stillValid;
        }

        StartJob(UUID player, String source, int priority, BusyPolicy policy, long expiresAtTick, BooleanSupplier stillValid, Launch launch,
                Runnable onLaunched) {
            this(player, source, priority, policy, expiresAtTick, stillValid, launch, onLaunched, null, null, null, 0L);
        }
    }

    private record Queued(StartJob job, long submitted, long order) {}

    private static final Comparator<Queued> ORDER = Comparator.<Queued>comparingInt(q -> -q.job().priority())
            .thenComparingLong(Queued::submitted)
            .thenComparingLong(Queued::order);

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final Map<UUID, List<Queued>> queues = new LinkedHashMap<>();
    private final Map<UUID, Long> lastEnded = new HashMap<>();
    private final Map<UUID, Long> lastHurt = new HashMap<>();
    private final Set<UUID> dead = new HashSet<>();
    private long counter;

    StartQueue(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    @Override
    public String serviceName() {
        return "start queue";
    }

    Outcome submit(StartJob job) {
        if (job.launch() instanceof Launch.Actions) {
            return launch(job) ? Outcome.LAUNCHED : Outcome.FAILED;
        }
        if (!valid(job)) {
            return Outcome.SKIPPED;
        }
        UUID player = job.player();
        if (waitsForCalm(job, now())) {
            return enqueue(job);
        }
        if (!isBusy(player)) {
            return launch(job) ? Outcome.LAUNCHED : Outcome.FAILED;
        }
        if (job.policy() == BusyPolicy.SKIP) {
            return Outcome.SKIPPED;
        }
        if (job.policy() == BusyPolicy.INTERRUPT && !dead.contains(player) && job.priority() > currentPriority(player)) {
            sessions.end(player, CloseReason.REPLACED, "Replaced by " + job.source());
            server.sequences().service().cancel(player, "Replaced by " + job.source());
            lastEnded.remove(player);
            return launch(job) ? Outcome.LAUNCHED : Outcome.FAILED;
        }
        return enqueue(job);
    }

    void tick() {
        if (queues.isEmpty()) {
            return;
        }
        long now = now();
        Iterator<Map.Entry<UUID, List<Queued>>> entries = queues.entrySet().iterator();
        List<UUID> players = new ArrayList<>();
        while (entries.hasNext()) {
            Map.Entry<UUID, List<Queued>> entry = entries.next();
            entry.getValue().removeIf(queued -> expired(queued.job(), now));
            if (entry.getValue().isEmpty() || server.online(entry.getKey()).isEmpty()) {
                entries.remove();
            } else {
                players.add(entry.getKey());
            }
        }
        for (UUID player : players) {
            if (isBusy(player)) {
                continue;
            }
            List<Queued> queue = queues.get(player);
            while (queue != null) {
                Queued next = queue.stream().filter(queued -> !waitsForCalm(queued.job(), now)).findFirst().orElse(null);
                if (next == null) {
                    break;
                }
                queue.remove(next);
                if (valid(next.job()) && launch(next.job())) {
                    break;
                }
            }
            if (queue != null && queue.isEmpty()) {
                queues.remove(player);
            }
        }
    }

    List<String> waitingForCalm(UUID player) {
        return queues.getOrDefault(player, List.of()).stream().map(Queued::job).filter(job -> job.calmUntilTick() > 0).map(StartJob::source).toList();
    }

    void sessionEnded(UUID player) {
        lastEnded.put(player, now());
    }

    void hurt(UUID player) {
        lastHurt.put(player, now());
    }

    private boolean waitsForCalm(StartJob job, long now) {
        Long hurt = lastHurt.get(job.player());
        return hurt != null && now < job.calmUntilTick() && now - hurt < CALM_TICKS;
    }

    @Override
    public void playerLeft(UUID player) {
        queues.remove(player);
        lastHurt.remove(player);
        lastEnded.remove(player);
        dead.remove(player);
    }

    void markDead(UUID player) {
        dead.add(player);
    }

    void markAlive(UUID player) {
        dead.remove(player);
    }

    @Override
    public void stop() {
        queues.clear();
        lastEnded.clear();
        lastHurt.clear();
        dead.clear();
    }

    boolean isBusy(UUID player) {
        if (sessions.hasSession(player) || server.sequences().service().isPlaying(player) || dead.contains(player)) {
            return true;
        }
        Long ended = lastEnded.get(player);
        return ended != null && now() - ended < GRACE_TICKS;
    }

    int queued(UUID player) {
        List<Queued> queue = queues.get(player);
        return queue == null ? 0 : queue.size();
    }

    List<String> queuedSources(UUID player) {
        List<String> sources = new ArrayList<>();
        List<Queued> queue = queues.get(player);
        if (queue != null) {
            queue.forEach(queued -> sources.add(queued.job().source()));
        }
        return sources;
    }

    private int currentPriority(UUID player) {
        return sessions.currentPriority(player);
    }

    private Outcome enqueue(StartJob job) {
        List<Queued> queue = queues.computeIfAbsent(job.player(), key -> new ArrayList<>());
        if (!job.source().isEmpty()) {
            queue.removeIf(queued -> queued.job().source().equals(job.source()));
        }
        Queued entry = new Queued(job, now(), counter++);
        queue.add(entry);
        queue.sort(ORDER);
        while (queue.size() > MAX_PER_PLAYER) {
            Queued dropped = queue.remove(queue.size() - 1);
            if (dropped == entry) {
                return Outcome.SKIPPED;
            }
        }
        return Outcome.QUEUED;
    }

    private boolean expired(StartJob job, long now) {
        return job.expiresAtTick() > 0 && now >= job.expiresAtTick();
    }

    private boolean valid(StartJob job) {
        try {
            return job.stillValid().getAsBoolean();
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox start check for " + job.source() + " failed", e);
            return false;
        }
    }

    private boolean launch(StartJob job) {
        boolean[] launched = {false};
        server.reactions().looseTurn(() -> launched[0] = launchInTurn(job));
        return launched[0];
    }

    private boolean launchInTurn(StartJob job) {
        UUID player = job.player();
        if (server.online(player).isEmpty()) {
            return false;
        }
        if (job.onBegin() != null) {
            job.onBegin().run();
        }
        try {
            return launchNow(job, player);
        } finally {
            if (job.onEnd() != null) {
                job.onEnd().run();
            }
        }
    }

    private boolean launchNow(StartJob job, UUID player) {
        boolean launched;
        try {
            launched = run(job);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not launch " + job.source() + " for " + player, e);
            launched = false;
        }
        if (launched && job.onLaunched() != null) {
            try {
                job.onLaunched().run();
            } catch (RuntimeException e) {
                server.platform().log().error("Talkbox start callback for " + job.source() + " failed", e);
            }
        }
        return launched;
    }

    private boolean run(StartJob job) {
        UUID player = job.player();
        if (job.launch() instanceof Launch.Actions actions) {
            NpcHandle npc = actions.npc();
            ActionRunner.runToEnd(actions.actions(), server.context(player, npc == null ? null : npc.npc(), npc, new HashMap<>(),
                    new SplittableRandom(server.options().seeds().getAsLong())));
            return true;
        }
        if (!server.isReady(player)) {
            return false;
        }
        if (job.launch() instanceof Launch.Sequence sequence) {
            TriggerMemory.Unfinished unfinished = server.triggers().service().unfinished(player, job.source())
                    .filter(TriggerMemory.Unfinished::begun).orElse(null);
            if (unfinished == null) {
                before(job);
            }
            return server.sequences().launch(player, sequence.sequence(), job.source(), unfinished);
        }
        Launch.Dialogue dialogue = (Launch.Dialogue) job.launch();
        NpcHandle handle = dialogue.npc() == null ? null : resolve(player, dialogue.npc());
        NpcDefinition npc = handle == null ? null : server.content().content().npc(handle.npc()).orElse(null);
        List<Participant> extras = new ArrayList<>();
        if (npc == null && dialogue.speaker() != null) {
            extras.add(dialogue.itemHandle() != null ? Participant.item(dialogue.speaker(), dialogue.itemHandle())
                    : Participant.narrator(dialogue.speaker()));
        }
        before(job);
        StartResult result = sessions.start(new StartSpec(player, npc == null ? null : handle, npc, extras, dialogue.dialogue(), dialogue.node(),
                dialogue.trigger(), job.priority()));
        return result.isStarted();
    }

    private void before(StartJob job) {
        if (job.beforeLaunch() == null) {
            return;
        }
        try {
            job.beforeLaunch().run();
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox pre-start actions for " + job.source() + " failed", e);
        }
        server.reactions().settle();
    }

    NpcHandle resolve(UUID player, NpcRef ref) {
        if (ref instanceof NpcRef.Handle handle) {
            return handle.handle();
        }
        TbId npc = ((NpcRef.ById) ref).npc();
        Optional<OnlinePlayer> online = server.online(player);
        NpcHandle best = null;
        double bestDistance = Double.MAX_VALUE;
        if (online.isPresent()) {
            for (NpcHandle handle : online.get().nearby().values()) {
                if (!handle.npc().equals(npc) || !server.isNpcVisible(player, handle)) {
                    continue;
                }
                double distance = server.platform().distanceTo(player, handle);
                if (best == null || distance < bestDistance) {
                    best = handle;
                    bestDistance = distance;
                }
            }
        }
        return best != null ? best : NpcHandle.virtual(npc);
    }

    private long now() {
        return server.platform().gameTime();
    }
}
