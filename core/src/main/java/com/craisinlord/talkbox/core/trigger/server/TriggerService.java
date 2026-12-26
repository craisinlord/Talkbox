package com.craisinlord.talkbox.core.trigger.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.craisinlord.talkbox.core.trigger.TriggerBusy;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerEventType;
import com.craisinlord.talkbox.core.trigger.TriggerScope;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

public final class TriggerService {
    public static final int DEATH_RELEASE_TICKS = 20;
    public static final int ITEM_DEBOUNCE_TICKS = 20;
    public static final int UNFINISHED_DELAY_TICKS = 40;
    public static final int INSIDE_CHECK_TICKS = 40;
    public static final int CALM_WAIT_TICKS = 600;
    public static final int MAX_HELD_EVENTS = 32;
    public static final int MAX_DEPTH = 4;
    public static final int MAX_DELAYED = 512;
    public static final int MAX_GLOBAL_DISPATCHES = 4_096;
    public static final String SOURCE_PREFIX = "trigger:";
    public static final String ITEM_PREFIX = "item:";

    public record Fired(TriggerIndex.Entry entry, TriggerLaunch.Outcome outcome) {}

    public record FireResult(boolean found, TriggerSelector.Verdict verdict, TriggerLaunch.Outcome outcome) {}

    private record Delayed(long due, UUID player, TriggerIndex.Entry entry, boolean force, boolean unfinished) {
        String source() {
            return SOURCE_PREFIX + entry.ref();
        }
    }

    private static final class Held {
        private final List<Occurrence> events = new ArrayList<>();
        private long releaseAt = -1L;
    }

    private final TriggerEnvironment env;
    private final RegionTracker regions = new RegionTracker();
    private final Map<UUID, Held> dead = new LinkedHashMap<>();
    private final List<Delayed> delayed = new ArrayList<>();
    private final Map<UUID, Long> itemDebounce = new HashMap<>();
    private TriggerIndex index = TriggerIndex.EMPTY;
    private final List<Launching> launching = new ArrayList<>();
    private int depth;
    private int launches;
    private boolean cascading;
    private int cascadeDispatches;
    private long cascadeTurn = -1L;

    private record Launching(UUID player, String ref) {}

    public TriggerService(TriggerEnvironment env) {
        this.env = Objects.requireNonNull(env, "env");
    }

    public TriggerIndex index() {
        return index;
    }

    public RegionTracker regions() {
        return regions;
    }

    public void reload(Collection<TriggerSet> sets) {
        index = TriggerIndex.build(sets == null ? List.of() : sets);
        regions.reseed();
        delayed.replaceAll(item -> exact(item.entry().ref())
                .filter(entry -> entry.trigger().type() == item.entry().trigger().type())
                .map(entry -> new Delayed(item.due(), item.player(), entry, item.force(), item.unfinished()))
                .orElse(null));
        delayed.removeIf(Objects::isNull);
    }

    private Optional<TriggerIndex.Entry> exact(String ref) {
        return index.byRef(ref).filter(entry -> entry.ref().equals(ref));
    }

    public void tick() {
        long now = env.gameTime();
        if (!dead.isEmpty()) {
            List<Map.Entry<UUID, Held>> released = new ArrayList<>();
            Iterator<Map.Entry<UUID, Held>> entries = dead.entrySet().iterator();
            while (entries.hasNext()) {
                Map.Entry<UUID, Held> entry = entries.next();
                if (entry.getValue().releaseAt >= 0 && now >= entry.getValue().releaseAt) {
                    released.add(entry);
                    entries.remove();
                }
            }
            for (Map.Entry<UUID, Held> entry : released) {
                UUID player = entry.getKey();
                env.setDead(player, false);
                rememberDeath(player, null);
                for (Occurrence occurrence : entry.getValue().events) {
                    dispatch(player, occurrence);
                }
                repeatUnfinished(player);
            }
        }
        if (!delayed.isEmpty()) {
            List<Delayed> due = new ArrayList<>();
            delayed.removeIf(item -> {
                if (item.due() <= now) {
                    due.add(item);
                    return true;
                }
                return false;
            });
            for (Delayed item : due) {
                if (!env.canReceive(item.player()) || env.isQueued(item.player(), item.source())) {
                    continue;
                }
                if (item.unfinished()) {
                    startUnfinished(item);
                    continue;
                }
                if (!item.force() && verdict(item.player(), item.entry()) != TriggerSelector.Verdict.READY) {
                    env.debug("Talkbox trigger " + item.entry().ref() + " no longer applies after its delay");
                    trackFirst(item.player(), item.entry(), TriggerLaunch.Outcome.SKIPPED);
                    continue;
                }
                trackFirst(item.player(), item.entry(), submit(item.player(), item.entry(), item.force(), null));
            }
        }
    }

    public void onQuestEvent(UUID player, QuestEvent event) {
        if (event instanceof QuestEvent.Move move) {
            for (Occurrence occurrence : regions.onMove(player, move.dimension(), move.x(), move.y(), move.z(), index, move.pieces())) {
                dispatch(player, occurrence);
            }
        } else if (event instanceof QuestEvent.Kill kill) {
            dispatch(player, new Occurrence.Killed(kill.entityType(), kill.tags()));
        } else if (event instanceof QuestEvent.AdvancementEarned earned) {
            dispatch(player, new Occurrence.Advancement(earned.advancement()));
        }
    }

    public List<Fired> onQuestChange(UUID player, TbId quest, QuestState state, String stage) {
        return onQuestChange(player, quest, state, stage, null, 0);
    }

    public List<Fired> onQuestChange(UUID player, TbId quest, QuestState state, String stage, String reason, int timesCompleted) {
        if (quest == null || state == null) {
            return List.of();
        }
        return dispatch(player, new Occurrence.QuestChanged(quest, state, stage, reason, timesCompleted));
    }

    public List<Fired> onJoin(UUID player, boolean freshState) {
        TriggerMemory memory = env.memory(player);
        boolean first = freshState && !memory.joined();
        if (!memory.joined()) {
            memory.markJoined(env.gameTime());
            env.memoryChanged(player);
        }
        List<Fired> results = new ArrayList<>(dispatch(player, new Occurrence.Joined(first)));
        if (first) {
            results.forEach(fired -> trackFirst(player, fired.entry(), fired.outcome()));
        } else if (!memory.unplayedFirst().isEmpty()) {
            env.turn(() -> results.addAll(repeatFirst(player, memory)));
        }
        if (!dead.containsKey(player) && memory.pendingDeath().filter(TriggerMemory.PendingDeath::respawned).isPresent()) {
            onRespawned(player);
        }
        repeatUnfinished(player);
        return results;
    }

    public Optional<TriggerMemory.Unfinished> unfinished(UUID player, String source) {
        return env.canReceive(player) && source.startsWith(SOURCE_PREFIX)
                ? Optional.ofNullable(env.memory(player).unfinished().get(source.substring(SOURCE_PREFIX.length()))) : Optional.empty();
    }

    public void leaveUnfinished(UUID player, String source, TriggerMemory.Unfinished value) {
        if (source.startsWith(SOURCE_PREFIX)) {
            setUnfinished(player, source.substring(SOURCE_PREFIX.length()), value);
        }
    }

    public void keepWaiting(UUID player, List<String> sources) {
        for (String source : sources) {
            if (source.startsWith(SOURCE_PREFIX)) {
                rememberUnfinished(player, source.substring(SOURCE_PREFIX.length()));
            }
        }
    }

    private void setUnfinished(UUID player, String ref, TriggerMemory.Unfinished value) {
        if (env.canReceive(player) && env.memory(player).setUnfinished(ref, value)) {
            env.memoryChanged(player);
        }
    }

    private void repeatUnfinished(UUID player) {
        if (!env.canReceive(player) || dead.containsKey(player) || !env.alive(player)) {
            return;
        }
        for (Map.Entry<String, TriggerMemory.Unfinished> each : List.copyOf(env.memory(player).unfinished().entrySet())) {
            Optional<TriggerIndex.Entry> found = exact(each.getKey());
            if (found.isEmpty() || each.getValue().begun() && !(found.get().trigger().start() instanceof Target.Sequence)) {
                setUnfinished(player, each.getKey(), null);
            } else if (!isDelayed(player, SOURCE_PREFIX + each.getKey()) && delayed.size() < MAX_DELAYED) {
                delayed.add(new Delayed(env.gameTime() + UNFINISHED_DELAY_TICKS, player, found.get(), each.getValue().begun(), true));
            }
        }
    }

    private void startUnfinished(Delayed item) {
        UUID player = item.player();
        String ref = item.entry().ref();
        if (!env.memory(player).unfinished().containsKey(ref) || dead.containsKey(player) || !env.alive(player)) {
            return;
        }
        TriggerSelector.Verdict verdict = item.force() ? TriggerSelector.Verdict.READY : verdict(player, item.entry());
        if (verdict != TriggerSelector.Verdict.READY) {
            env.debug("Talkbox trigger " + ref + " was left unfinished by " + player + " and no longer applies: " + verdict.describe());
            if (verdict != TriggerSelector.Verdict.NO_NPC) {
                setUnfinished(player, ref, null);
            } else if (item.entry().trigger().inside() != null) {
                keepForLater(player, item.entry());
            }
            return;
        }
        if (submit(player, item.entry(), item.force(), null, true) == TriggerLaunch.Outcome.FAILED) {
            setUnfinished(player, ref, null);
        }
    }

    private List<Fired> repeatFirst(UUID player, TriggerMemory memory) {
        List<Fired> results = new ArrayList<>();
        for (String ref : List.copyOf(memory.unplayedFirst())) {
            Optional<TriggerIndex.Entry> found = exact(ref);
            if (found.isEmpty() || found.get().trigger().type() != TriggerEventType.FIRST_JOIN) {
                setUnplayed(player, ref, false);
                continue;
            }
            TriggerLaunch.Outcome outcome = verdict(player, found.get()) == TriggerSelector.Verdict.READY
                    ? start(player, found.get(), null) : TriggerLaunch.Outcome.SKIPPED;
            trackFirst(player, found.get(), outcome);
            results.add(new Fired(found.get(), outcome));
        }
        return results;
    }

    private void trackFirst(UUID player, TriggerIndex.Entry entry, TriggerLaunch.Outcome outcome) {
        if (entry.trigger().type() == TriggerEventType.FIRST_JOIN) {
            boolean waiting = outcome == TriggerLaunch.Outcome.QUEUED
                    && (isDelayed(player, SOURCE_PREFIX + entry.ref()) || entry.trigger().expireTicks() <= 0);
            setUnplayed(player, entry.ref(), waiting);
        }
    }

    private void setUnplayed(UUID player, String ref, boolean unplayed) {
        if (env.canReceive(player) && env.memory(player).setUnplayedFirst(ref, unplayed)) {
            env.memoryChanged(player);
        }
    }

    public void onDied(UUID player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {
        Held held = dead.computeIfAbsent(player, key -> new Held());
        held.releaseAt = -1L;
        env.setDead(player, true);
        Occurrence.Died died = new Occurrence.Died(damageType, damageTags, killerType, killerTags);
        hold(held, died);
        rememberDeath(player, matching(died).isEmpty() ? null : new TriggerMemory.PendingDeath(died, false));
    }

    private void rememberDeath(UUID player, TriggerMemory.PendingDeath death) {
        if (env.canReceive(player) && env.memory(player).setPendingDeath(death)) {
            env.memoryChanged(player);
        }
    }

    private Held missedDeath(UUID player, Occurrence.Died died) {
        Held held = new Held();
        dead.put(player, held);
        env.setDead(player, true);
        hold(held, died);
        return held;
    }

    public void onRespawned(UUID player) {
        Held held = dead.get(player);
        Occurrence respawned = new Occurrence.Respawned();
        TriggerMemory.PendingDeath pending = env.canReceive(player) ? env.memory(player).pendingDeath().orElse(null) : null;
        if (held == null) {
            if (pending == null) {
                dispatch(player, respawned);
                repeatUnfinished(player);
                return;
            }
            held = missedDeath(player, pending.died());
        }
        if (pending != null) {
            rememberDeath(player, new TriggerMemory.PendingDeath(pending.died(), true));
        }
        hold(held, respawned);
        held.releaseAt = env.gameTime() + DEATH_RELEASE_TICKS;
    }

    public boolean isDead(UUID player) {
        return dead.containsKey(player);
    }

    public List<Fired> onSleep(UUID player, boolean started, boolean morning) {
        return dispatch(player, new Occurrence.Slept(started, morning));
    }

    public void onVariableChanged(UUID player, VariableRef variable, Value old, Value now, Collection<UUID> sharing) {
        if (variable == null || index.forType(TriggerEventType.FLAG).isEmpty()) {
            return;
        }
        Occurrence occurrence = new Occurrence.FlagChanged(variable, old, now);
        if (matching(occurrence).isEmpty()) {
            return;
        }
        if (variable.scope() == VariableScope.GLOBAL) {
            dispatchToAll(occurrence, env.audience());
        } else if (variable.scope() == VariableScope.VILLAGE || variable.scope() == VariableScope.TEAM) {
            dispatchToAll(occurrence, sharing);
        } else if (variable.scope() == VariableScope.PLAYER && player != null) {
            dispatch(player, occurrence);
        }
    }

    private void dispatchToAll(Occurrence occurrence, Collection<UUID> audience) {
        boolean outermost = !cascading;
        long turn = env.turnId();
        if (outermost) {
            cascading = true;
            if (turn < 0 || turn != cascadeTurn) {
                cascadeDispatches = 0;
            }
            cascadeTurn = turn;
        }
        try {
            for (UUID target : new ArrayList<>(audience)) {
                if (cascadeDispatches >= MAX_GLOBAL_DISPATCHES) {
                    env.debug("Talkbox skipped " + occurrence.type().id() + " triggers: global changes keep causing each other");
                    return;
                }
                cascadeDispatches++;
                dispatch(target, occurrence);
            }
        } finally {
            if (outermost) {
                cascading = false;
            }
        }
    }

    public boolean postCustom(UUID player, TbId event) {
        if (player == null || event == null) {
            return false;
        }
        return started(dispatch(player, new Occurrence.Custom(event)));
    }

    public boolean postAddon(UUID player, TbId kind, Object payload) {
        return player != null && kind != null && started(dispatch(player, new Occurrence.Addon(kind, payload)));
    }

    private static boolean started(List<Fired> results) {
        for (Fired fired : results) {
            if (fired.outcome() == TriggerLaunch.Outcome.LAUNCHED || fired.outcome() == TriggerLaunch.Outcome.QUEUED) {
                return true;
            }
        }
        return false;
    }

    public ItemUseResult onItemUse(UUID player, ItemUse use) {
        if (player == null || use == null || !env.canReceive(player) || dead.containsKey(player)) {
            return ItemUseResult.PASS;
        }
        if (use.ref() != null && use.ref().hasStart()) {
            return fromItemData(player, use, use.ref());
        }
        boolean started = false;
        int consume = 0;
        for (Fired fired : dispatch(player, new Occurrence.ItemUsed(use.item(), use.tags(), use.sneaking()))) {
            if (fired.outcome() == TriggerLaunch.Outcome.LAUNCHED) {
                started = true;
                consume = Math.max(consume, fired.entry().trigger().consume());
            }
        }
        return started ? new ItemUseResult(true, consume) : ItemUseResult.PASS;
    }

    public FireResult fire(UUID player, String ref, boolean force) {
        Optional<TriggerIndex.Entry> entry = ref == null ? Optional.empty() : index.byRef(ref);
        if (entry.isEmpty()) {
            return new FireResult(false, null, null);
        }
        if (!env.canReceive(player)) {
            return new FireResult(true, null, TriggerLaunch.Outcome.FAILED);
        }
        TriggerSelector.Verdict verdict = force ? TriggerSelector.Verdict.READY : verdict(player, entry.get());
        if (verdict != TriggerSelector.Verdict.READY) {
            return new FireResult(true, verdict, TriggerLaunch.Outcome.SKIPPED);
        }
        TriggerLaunch.Outcome outcome = force ? submit(player, entry.get(), true, null) : start(player, entry.get(), null);
        return new FireResult(true, verdict, outcome);
    }

    public TriggerSelector.Verdict verdict(UUID player, TriggerIndex.Entry entry) {
        TriggerDefinition trigger = entry.trigger();
        return TriggerSelector.check(trigger, entry.ref(), memoryFor(player, trigger), env.gameTime(), env.day(player),
                () -> env.context(player, trigger.npc()), () -> env.npcNearby(player, trigger.npc()));
    }

    public int reset(UUID player, String setOrRef) {
        TriggerMemory mine = env.memory(player);
        TriggerMemory world = env.worldMemory();
        int removed;
        if (setOrRef == null || setOrRef.isBlank()) {
            removed = mine.clear();
            for (TriggerIndex.Entry entry : index.all()) {
                if (entry.trigger().scope() == TriggerScope.WORLD && world.forget(entry.ref())) {
                    removed++;
                }
            }
        } else if (setOrRef.contains(TriggerSet.REF_SEPARATOR)) {
            String ref = index.byRef(setOrRef).map(TriggerIndex.Entry::ref).orElse(setOrRef);
            removed = (mine.forget(ref) ? 1 : 0) + (world.forget(ref) ? 1 : 0);
        } else {
            String prefix = setOrRef + TriggerSet.REF_SEPARATOR;
            removed = mine.forgetPrefix(prefix) + world.forgetPrefix(prefix);
        }
        env.memoryChanged(player);
        env.memoryChanged(null);
        return removed;
    }

    public List<String> describe(UUID playerOrNull) {
        List<String> lines = new ArrayList<>();
        long sets = index.all().stream().map(entry -> entry.set().id()).distinct().count();
        lines.add("Talkbox triggers: " + index.size() + " in " + sets + (sets == 1 ? " set" : " sets"));
        for (TriggerIndex.Entry entry : index.all()) {
            TriggerDefinition trigger = entry.trigger();
            StringBuilder line = new StringBuilder("  ").append(entry.ref()).append(" [").append(trigger.type().id());
            if (trigger.scope() == TriggerScope.WORLD) {
                line.append(", world");
            }
            line.append(']');
            if (playerOrNull != null && env.canReceive(playerOrNull)) {
                int count = memoryFor(playerOrNull, trigger).count(entry.ref());
                line.append(" fired ").append(count).append(count == 1 ? " time" : " times");
                line.append(", ").append(verdict(playerOrNull, entry).describe());
            }
            lines.add(line.toString());
        }
        return lines;
    }

    public void playerLeft(UUID player) {
        regions.forget(player);
        dead.remove(player);
        itemDebounce.remove(player);
        delayed.removeIf(item -> item.player().equals(player));
    }

    public void clear() {
        regions.clear();
        dead.clear();
        delayed.clear();
        itemDebounce.clear();
    }

    public int delayedCount(UUID player) {
        int count = 0;
        for (Delayed item : delayed) {
            if (item.player().equals(player)) {
                count++;
            }
        }
        return count;
    }

    public Runnable withCauses(Runnable reaction) {
        if (launching.isEmpty()) {
            return reaction;
        }
        List<Launching> causes = List.copyOf(launching);
        return () -> {
            launching.addAll(causes);
            try {
                reaction.run();
            } finally {
                causes.forEach(launching::remove);
            }
        };
    }

    public List<Fired> dispatch(UUID player, Occurrence occurrence) {
        List<Fired> results = new ArrayList<>();
        env.turn(() -> results.addAll(dispatchNow(player, occurrence)));
        return results;
    }

    private List<Fired> dispatchNow(UUID player, Occurrence occurrence) {
        List<TriggerIndex.Entry> candidates = matching(occurrence);
        if (candidates.isEmpty() || player == null || !env.canReceive(player)) {
            return List.of();
        }
        Held held = dead.get(player);
        if (held != null) {
            hold(held, occurrence);
            return List.of();
        }
        if (depth >= MAX_DEPTH) {
            env.debug("Talkbox skipped " + occurrence.type().id() + " triggers for " + player + ": triggers nested too deeply");
            return List.of();
        }
        List<TriggerIndex.Entry> ready = new ArrayList<>();
        boolean everyone = occurrence instanceof Occurrence.FlagChanged flag
                && (flag.variable().scope() == VariableScope.GLOBAL || flag.variable().scope() == VariableScope.VILLAGE
                        || flag.variable().scope() == VariableScope.TEAM);
        for (TriggerIndex.Entry entry : candidates) {
            if (isLaunching(player, entry, everyone)) {
                env.debug("Talkbox trigger " + entry.ref() + " skipped for " + player + ": caused by itself");
                continue;
            }
            TriggerSelector.Verdict verdict = verdict(player, entry);
            if (verdict == TriggerSelector.Verdict.READY) {
                ready.add(entry);
            } else {
                env.debug("Talkbox trigger " + entry.ref() + " skipped for " + player + ": " + verdict.describe());
            }
        }
        if (ready.isEmpty()) {
            return List.of();
        }
        String itemHandle = occurrence instanceof Occurrence.ItemUsed used ? ITEM_PREFIX + used.item() : null;
        List<Fired> results = new ArrayList<>();
        int checkedAt = launches;
        depth++;
        try {
            for (TriggerIndex.Entry entry : TriggerSelector.order(ready, TriggerIndex.Entry::trigger)) {
                if (launches != checkedAt && verdict(player, entry) != TriggerSelector.Verdict.READY) {
                    results.add(new Fired(entry, TriggerLaunch.Outcome.SKIPPED));
                    continue;
                }
                results.add(new Fired(entry, start(player, entry, itemHandle)));
            }
        } finally {
            depth--;
        }
        return results;
    }

    private List<TriggerIndex.Entry> matching(Occurrence occurrence) {
        List<TriggerIndex.Entry> candidates = index.forType(occurrence.type());
        if (candidates.isEmpty()) {
            return List.of();
        }
        List<TriggerIndex.Entry> matches = new ArrayList<>();
        for (TriggerIndex.Entry entry : candidates) {
            if (entry.trigger().matches(occurrence, entry.ref())) {
                matches.add(entry);
            }
        }
        return matches;
    }

    private void hold(Held held, Occurrence occurrence) {
        if (held.events.size() < MAX_HELD_EVENTS && !matching(occurrence).isEmpty()) {
            held.events.add(occurrence);
        }
    }

    private TriggerLaunch.Outcome start(UUID player, TriggerIndex.Entry entry, String itemHandle) {
        String source = SOURCE_PREFIX + entry.ref();
        TriggerDefinition trigger = entry.trigger();
        if (env.leaving(player) && (trigger.start() != null || trigger.delayTicks() > 0)) {
            rememberUnfinished(player, entry.ref());
            return TriggerLaunch.Outcome.QUEUED;
        }
        if (isDelayed(player, source) || env.isQueued(player, source)) {
            return TriggerLaunch.Outcome.SKIPPED;
        }
        if (trigger.delayTicks() > 0) {
            if (delayed.size() >= MAX_DELAYED) {
                return TriggerLaunch.Outcome.SKIPPED;
            }
            delayed.add(new Delayed(env.gameTime() + trigger.delayTicks(), player, entry, false, false));
            return TriggerLaunch.Outcome.QUEUED;
        }
        return submit(player, entry, false, itemHandle);
    }

    private TriggerLaunch.Outcome submit(UUID player, TriggerIndex.Entry entry, boolean force, String itemHandle) {
        return submit(player, entry, force, itemHandle, false);
    }

    private TriggerLaunch.Outcome submit(UUID player, TriggerIndex.Entry entry, boolean force, String itemHandle, boolean unfinished) {
        if (isLaunching(player, entry, false)) {
            return TriggerLaunch.Outcome.SKIPPED;
        }
        TriggerDefinition trigger = entry.trigger();
        long now = env.gameTime();
        boolean placed = trigger.inside() != null && !force;
        if (placed && !env.inside(player, trigger.inside())) {
            keepForLater(player, entry);
            return TriggerLaunch.Outcome.QUEUED;
        }
        BooleanSupplier valid = force ? () -> true
                : () -> !isLaunching(player, entry, false) && verdict(player, entry) == TriggerSelector.Verdict.READY && inPlace(player, entry);
        Launching mark = new Launching(player, entry.ref());
        long calmUntil = trigger.whenCalm() && !force ? now + CALM_WAIT_TICKS : 0L;
        long expires = trigger.expireTicks() > 0 && !unfinished && !placed ? Math.max(now, calmUntil) + trigger.expireTicks() : 0L;
        TriggerLaunch launch = new TriggerLaunch(player, SOURCE_PREFIX + entry.ref(), trigger.priority(),
                unfinished ? TriggerBusy.QUEUE : trigger.busy(), expires, valid, trigger.start(), trigger.actions(), trigger.npc(),
                trigger.speaker(), itemHandle, trigger.kind(), () -> launched(player, entry), () -> launching.add(mark),
                () -> launching.remove(mark), calmUntil);
        TriggerLaunch.Outcome outcome = submit(launch);
        if (placed && outcome == TriggerLaunch.Outcome.QUEUED) {
            rememberUnfinished(player, entry.ref());
        }
        env.debug("Talkbox trigger " + entry.ref() + " for " + player + ": " + outcome);
        return outcome;
    }

    private boolean inPlace(UUID player, TriggerIndex.Entry entry) {
        TriggerDefinition trigger = entry.trigger();
        if (trigger.whenCalm() && trigger.event() instanceof TriggerEvent.Region region && !region.leave()
                && !regions.inside(player).contains(entry.ref())) {
            return false;
        }
        String structure = trigger.inside();
        if (structure == null || env.inside(player, structure)) {
            return true;
        }
        keepForLater(player, entry);
        return false;
    }

    private void keepForLater(UUID player, TriggerIndex.Entry entry) {
        rememberUnfinished(player, entry.ref());
        if (!isDelayed(player, SOURCE_PREFIX + entry.ref()) && delayed.size() < MAX_DELAYED) {
            delayed.add(new Delayed(env.gameTime() + INSIDE_CHECK_TICKS, player, entry, false, true));
        }
    }

    private void rememberUnfinished(UUID player, String ref) {
        if (env.canReceive(player) && !env.memory(player).unfinished().containsKey(ref)) {
            setUnfinished(player, ref, TriggerMemory.Unfinished.NOT_STARTED);
        }
    }

    private TriggerLaunch.Outcome submit(TriggerLaunch launch) {
        TriggerLaunch.Outcome[] outcome = {TriggerLaunch.Outcome.FAILED};
        env.turn(() -> outcome[0] = env.submit(launch));
        return outcome[0];
    }

    private boolean isLaunching(UUID player, TriggerIndex.Entry entry, boolean forAnyone) {
        if (launching.isEmpty()) {
            return false;
        }
        boolean shared = forAnyone || entry.trigger().scope() == TriggerScope.WORLD;
        for (Launching mark : launching) {
            if (mark.ref().equals(entry.ref()) && (shared || mark.player().equals(player))) {
                return true;
            }
        }
        return false;
    }

    private void launched(UUID player, TriggerIndex.Entry entry) {
        launches++;
        TriggerDefinition trigger = entry.trigger();
        memoryFor(player, trigger).record(entry.ref(), env.gameTime(), env.day(player));
        env.memoryChanged(trigger.scope() == TriggerScope.WORLD ? null : player);
        if (trigger.type() == TriggerEventType.FIRST_JOIN) {
            setUnplayed(player, entry.ref(), false);
        }
        setUnfinished(player, entry.ref(), null);
        env.fired(player, entry.set().id(), trigger.key());
    }

    private ItemUseResult fromItemData(UUID player, ItemUse use, ItemRef ref) {
        long now = env.gameTime();
        Long last = itemDebounce.get(player);
        if (last != null && now - last < ITEM_DEBOUNCE_TICKS) {
            return ItemUseResult.PASS;
        }
        Optional<Target> target = ref.target();
        if (target.isEmpty()) {
            env.debug("Talkbox ignored the talkbox data on " + use.item() + ": the dialogue or sequence id is invalid");
            return ItemUseResult.PASS;
        }
        itemDebounce.put(player, now);
        String handle = ITEM_PREFIX + use.item();
        TriggerLaunch launch = new TriggerLaunch(player, handle, 0, TriggerBusy.SKIP, 0L, null, target.get(), List.of(),
                ref.npcId().orElse(null), ref.speakerId().orElse(null), handle, TriggerKind.ITEM_USE, null);
        TriggerLaunch.Outcome outcome = submit(launch);
        return outcome == TriggerLaunch.Outcome.LAUNCHED ? new ItemUseResult(true, ref.consume()) : ItemUseResult.PASS;
    }

    private boolean isDelayed(UUID player, String source) {
        for (Delayed item : delayed) {
            if (item.player().equals(player) && item.source().equals(source)) {
                return true;
            }
        }
        return false;
    }

    private TriggerMemory memoryFor(UUID player, TriggerDefinition trigger) {
        return trigger.scope() == TriggerScope.WORLD ? env.worldMemory() : env.memory(player);
    }
}
