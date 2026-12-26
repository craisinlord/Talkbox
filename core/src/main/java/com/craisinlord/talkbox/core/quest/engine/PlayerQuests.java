package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.RunningActions;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestLookup;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import com.craisinlord.talkbox.core.quest.def.RewardGroup;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.quest.def.ObjectiveGroup;
import com.craisinlord.talkbox.core.quest.def.QuestClock;
import com.craisinlord.talkbox.core.quest.def.Repeatability;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

public final class PlayerQuests implements QuestService {
    public static final int DEFAULT_MAX_TRACKED = 3;
    public static final int MAX_CASCADE_DEPTH = 16;
    public static final int MAX_CASCADE_RUNS = 256;

    private final QuestLookup lookup;
    private final QuestProgress progress;
    private final Supplier<? extends ActionContext> context;
    private final QuestListener listener;
    private final int maxTracked;
    private final LongSupplier realClock;
    private final Set<StageRef> leaving = new HashSet<>();
    private final Set<TbId> starting = new HashSet<>();
    private final Set<TbId> deferredStarts = new LinkedHashSet<>();
    private int cascadeDepth;
    private int cascadeRuns;

    private record StageRef(TbId quest, String stage) {}

    public PlayerQuests(QuestLookup lookup, QuestProgress progress, Supplier<? extends ActionContext> context, QuestListener listener) {
        this(lookup, progress, context, listener, DEFAULT_MAX_TRACKED);
    }

    public PlayerQuests(
            QuestLookup lookup,
            QuestProgress progress,
            Supplier<? extends ActionContext> context,
            QuestListener listener,
            int maxTracked) {
        this(lookup, progress, context, listener, maxTracked, System::currentTimeMillis);
    }

    public PlayerQuests(
            QuestLookup lookup,
            QuestProgress progress,
            Supplier<? extends ActionContext> context,
            QuestListener listener,
            int maxTracked,
            LongSupplier realClock) {
        this.lookup = Objects.requireNonNull(lookup, "lookup");
        this.progress = Objects.requireNonNull(progress, "progress");
        this.context = Objects.requireNonNull(context, "context");
        this.listener = listener == null ? QuestListener.NONE : listener;
        this.maxTracked = Math.max(1, maxTracked);
        this.realClock = Objects.requireNonNull(realClock, "realClock");
    }

    public long realTime() {
        return realClock.getAsLong();
    }

    public QuestProgress progress() {
        return progress;
    }

    public QuestLookup lookup() {
        return lookup;
    }

    @Override
    public QuestState state(TbId quest) {
        return progress.get(quest).map(QuestRecord::state).orElse(QuestState.NOT_STARTED);
    }

    @Override
    public Optional<String> currentStage(TbId quest) {
        return progress.get(quest)
                .filter(r -> r.state() == QuestState.ACTIVE || r.state() == QuestState.COMPLETED)
                .map(QuestRecord::stage);
    }

    @Override
    public int objectiveProgress(TbId quest, String objective) {
        return progress.get(quest).map(r -> r.objective(objective)).orElse(0);
    }

    @Override
    public boolean objectiveComplete(TbId quest, String objective) {
        Optional<ObjectiveDefinition> definition = lookup.quest(quest).flatMap(d -> d.objective(objective));
        return definition.isPresent() && definition.get().isDone(objectiveProgress(quest, objective));
    }

    @Override
    public int timesCompleted(TbId quest) {
        return progress.get(quest).map(QuestRecord::timesCompleted).orElse(0);
    }

    @Override
    public OptionalLong timeLeftMillis(TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        QuestRecord record = activeRecord(quest);
        if (def.isEmpty() || record == null || !def.get().hasTimers()) {
            return OptionalLong.empty();
        }
        return timeLeft(def.get(), record, context.get());
    }

    @Override
    public long cooldownLeftMillis(TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        QuestRecord record = progress.get(quest).orElse(null);
        if (def.isEmpty() || record == null || record.state() != QuestState.TURNED_IN || !def.get().repeat().repeatable()
                || def.get().repeat().limitReached(record.timesCompleted())) {
            return 0;
        }
        return def.get().repeat().remainingMillis(record.lastCompletion(), now(context.get()));
    }

    @Override
    public Optional<String> failReason(TbId quest) {
        return progress.get(quest).filter(r -> r.state() == QuestState.FAILED).map(QuestRecord::failReason);
    }

    public boolean canAbandon(TbId quest) {
        QuestRecord record = progress.get(quest).orElse(null);
        return record != null && record.isOpen() && lookup.quest(quest).map(QuestDefinition::abandonable).orElse(false);
    }

    @Override
    public Availability availability(TbId quest) {
        Optional<QuestDefinition> found = lookup.quest(quest);
        if (found.isEmpty()) {
            return Availability.UNKNOWN_QUEST;
        }
        QuestDefinition def = found.get();
        QuestRecord record = progress.get(quest).orElse(null);
        QuestState state = record == null ? QuestState.NOT_STARTED : record.state();
        if (state == QuestState.ACTIVE || state == QuestState.COMPLETED) {
            return Availability.IN_PROGRESS;
        }
        if (state == QuestState.TURNED_IN && (!def.repeat().repeatable() || def.repeat().limitReached(record.timesCompleted()))) {
            return Availability.DONE;
        }
        if (state == QuestState.FAILED && !def.retry()) {
            return Availability.FAILED;
        }
        ActionContext ctx = state == QuestState.TURNED_IN || def.prerequisites() != Condition.ALWAYS ? context.get() : null;
        if (state == QuestState.TURNED_IN && !def.repeat().isReady(record.lastCompletion(), now(ctx))) {
            return Availability.ON_COOLDOWN;
        }
        for (TbId required : def.requires()) {
            if (timesCompleted(required) <= 0) {
                return Availability.LOCKED;
            }
        }
        return def.prerequisites() == Condition.ALWAYS || QuestGuard.passes(quest, def.prerequisites(), ctx) ? Availability.AVAILABLE : Availability.LOCKED;
    }

    public List<TbId> availableQuests() {
        List<TbId> result = new ArrayList<>();
        for (QuestDefinition def : lookup.quests()) {
            if (availability(def.id()).canStart()) {
                result.add(def.id());
            }
        }
        return result;
    }

    public List<TbId> discoverableQuests() {
        List<TbId> result = new ArrayList<>();
        for (TbId id : availableQuests()) {
            if (lookup.quest(id).map(d -> !d.hiddenUntilStarted()).orElse(false)) {
                result.add(id);
            }
        }
        return result;
    }

    @Override
    public boolean start(TbId quest) {
        return turn(quest, () -> startNow(quest));
    }

    private boolean startNow(TbId quest) {
        if (!availability(quest).canStart()) {
            return false;
        }
        if (!starting.add(quest)) {
            deferredStarts.add(quest);
            return true;
        }
        try {
            begin(quest);
        } finally {
            starting.remove(quest);
        }
        return true;
    }

    private void begin(TbId quest) {
        QuestDefinition def = lookup.quest(quest).orElseThrow();
        ActionContext ctx = context.get();
        String first = def.firstStage().key();
        progress.put(quest, QuestRecord.started(first, ctx.gameTime(), realTime(), progress.get(quest).orElse(null)));
        emit(new QuestChange.Started(quest, first));
        if (def.trackOnStart()) {
            track(quest);
        }
        applyEvent(def, QuestEvent.POLL, ctx);
        settle(def, ctx);
    }

    private void startDeferred() {
        if (deferredStarts.isEmpty() || cascadeDepth > 0) {
            return;
        }
        List<TbId> quests = new ArrayList<>(deferredStarts);
        deferredStarts.clear();
        for (TbId quest : quests) {
            try {
                start(quest);
            } catch (RuntimeException e) {
                QuestGuard.report(quest, e);
            }
        }
    }

    @Override
    public boolean advanceStage(TbId quest) {
        return turn(quest, () -> advanceStageNow(quest));
    }

    private boolean advanceStageNow(TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        if (def.isEmpty() || activeRecord(quest) == null) {
            return false;
        }
        ActionContext ctx = context.get();
        advance(def.get(), ctx);
        settle(def.get(), ctx);
        return true;
    }

    @Override
    public boolean setStage(TbId quest, String stage) {
        return turn(quest, () -> setStageNow(quest, stage));
    }

    private boolean setStageNow(TbId quest, String stage) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        QuestRecord record = progress.get(quest).orElse(null);
        if (def.isEmpty() || def.get().stage(stage).isEmpty() || record == null) {
            return false;
        }
        if (record.state() != QuestState.ACTIVE && record.state() != QuestState.COMPLETED) {
            return false;
        }
        ActionContext ctx = context.get();
        enterStage(def.get(), stage);
        applyEvent(def.get(), QuestEvent.POLL, ctx);
        settle(def.get(), ctx);
        return true;
    }

    @Override
    public boolean addProgress(TbId quest, String objective, int amount) {
        return turn(quest, () -> addProgressNow(quest, objective, amount));
    }

    private boolean addProgressNow(TbId quest, String objective, int amount) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        QuestRecord record = activeRecord(quest);
        if (def.isEmpty() || record == null) {
            return false;
        }
        Optional<ObjectiveDefinition> target = def.get().stage(record.stage()).flatMap(s -> s.objective(objective));
        if (target.isEmpty()) {
            return false;
        }
        int previous = record.objective(objective);
        int next = target.get().clamp((int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, (long) previous + amount)));
        if (next != previous) {
            setObjective(quest, record, target.get(), previous, next);
            settle(def.get(), context.get());
        }
        return true;
    }

    @Override
    public boolean complete(TbId quest) {
        return turn(quest, () -> completeNow(quest));
    }

    private boolean completeNow(TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        if (def.isEmpty() || activeRecord(quest) == null) {
            return false;
        }
        markCompleted(def.get(), context.get());
        return true;
    }

    @Override
    public boolean turnIn(TbId quest) {
        return turnIn(quest, Map.of());
    }

    @Override
    public boolean turnIn(TbId quest, Map<String, String> choices) {
        return turn(quest, () -> turnInNow(quest, choices));
    }

    private boolean turnInNow(TbId quest, Map<String, String> choices) {
        Optional<QuestDefinition> found = lookup.quest(quest);
        if (found.isEmpty() || state(quest) != QuestState.COMPLETED) {
            return false;
        }
        QuestDefinition def = found.get();
        choices.forEach((group, option) -> chooseReward(quest, group, option));
        QuestRecord record = progress.get(quest).orElseThrow();
        for (RewardGroup group : def.rewardChoices()) {
            String chosen = record.rewardChoices().get(group.key());
            if (chosen == null || group.option(chosen).isEmpty()) {
                return false;
            }
        }
        ActionContext ctx = context.get();
        List<ObjectiveDefinition> required = requiredObjectives(def, record);
        for (ObjectiveDefinition objective : required) {
            if (!objective.logic().readyForTurnIn(objective.required(), ctx)) {
                return false;
            }
        }
        List<ItemTake> takes = new ArrayList<>();
        required.forEach(objective -> objective.logic().takenAtTurnIn(objective.required()).ifPresent(takes::add));
        for (ObjectiveDefinition objective : finishedEarlier(def, record)) {
            objective.logic().takenAtTurnIn(objective.required()).ifPresent(takes::add);
        }
        QuestRecord turnedIn = record.turnedIn(ctx.gameTime(), realTime(), day(ctx));
        progress.put(quest, turnedIn);
        if (!takes.isEmpty() && !ctx.effects().takeAllItems(takes)) {
            progress.put(quest, record);
            return false;
        }
        for (ObjectiveDefinition objective : required) {
            objective.logic().onTurnIn(objective.required(), ctx);
        }
        run(quest, def.rewards(), ctx);
        for (RewardGroup group : def.rewardChoices()) {
            group.option(turnedIn.rewardChoices().get(group.key())).ifPresent(option -> run(quest, option.actions(), ctx));
        }
        for (ObjectiveDefinition bonus : earnedBonuses(def, record)) {
            run(quest, bonus.bonus(), ctx);
        }
        emit(new QuestChange.TurnedIn(quest, turnedIn.timesCompleted()));
        if (state(quest) == QuestState.TURNED_IN) {
            untrack(quest);
        }
        return true;
    }

    @Override
    public boolean chooseReward(TbId quest, String group, String option) {
        QuestRecord record = progress.get(quest).orElse(null);
        if (record == null || (record.state() != QuestState.ACTIVE && record.state() != QuestState.COMPLETED)) {
            return false;
        }
        boolean valid = lookup.quest(quest)
                .flatMap(d -> d.rewardGroup(group))
                .flatMap(g -> g.option(option))
                .isPresent();
        if (valid) {
            progress.put(quest, record.withChoice(group, option));
        }
        return valid;
    }

    @Override
    public boolean fail(TbId quest) {
        return turn(quest, () -> fail(quest, QuestChange.Reason.REQUESTED));
    }

    @Override
    public boolean abandon(TbId quest) {
        return turn(quest, () -> abandonNow(quest));
    }

    private boolean abandonNow(TbId quest) {
        Optional<QuestDefinition> def = lookup.quest(quest);
        QuestRecord record = progress.get(quest).orElse(null);
        if (def.isEmpty() || record == null || !record.isOpen() || !def.get().abandonable()) {
            return false;
        }
        if (record.timesCompleted() > 0) {
            progress.put(quest, record.restoredAfterAbandon());
            progress.untrack(quest);
        } else {
            progress.remove(quest);
        }
        emit(new QuestChange.Abandoned(quest));
        run(quest, def.get().onAbandon(), context.get());
        return true;
    }

    @Override
    public boolean reset(TbId quest) {
        return turn(quest, () -> resetNow(quest));
    }

    private boolean resetNow(TbId quest) {
        if (progress.get(quest).isEmpty()) {
            return false;
        }
        progress.remove(quest);
        emit(new QuestChange.Reset(quest));
        return true;
    }

    public boolean hasActive() {
        for (TbId quest : progress.questIds()) {
            if (activeRecord(quest) != null && lookup.quest(quest).isPresent()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean post(QuestEvent event) {
        return turn(() -> postNow(event));
    }

    private boolean postNow(QuestEvent event) {
        ActionContext ctx = null;
        boolean changed = false;
        for (TbId quest : progress.questIds()) {
            Optional<QuestDefinition> def = lookup.quest(quest);
            if (def.isEmpty() || activeRecord(quest) == null) {
                continue;
            }
            if (ctx == null) {
                ctx = context.get();
            }
            ActionContext shared = ctx;
            try {
                changed |= within(quest, () -> {
                    if (checkFailure(def.get(), shared)) {
                        return true;
                    }
                    QuestRecord before = activeRecord(quest);
                    boolean applied = applyEvent(def.get(), event, shared);
                    if (!applied && event != QuestEvent.POLL) {
                        return false;
                    }
                    settle(def.get(), shared);
                    return applied || activeRecord(quest) != before;
                });
            } catch (RuntimeException e) {
                QuestGuard.report(quest, e);
            }
        }
        return changed;
    }

    public boolean poll() {
        return turn(this::pollNow);
    }

    private boolean pollNow() {
        startDeferred();
        boolean changed = post(QuestEvent.POLL);
        for (TbId quest : progress.questIds()) {
            changed |= state(quest) == QuestState.COMPLETED && finishPending(quest);
        }
        return changed;
    }

    private boolean finishPending(TbId quest) {
        if (lookup.quest(quest).filter(def -> def.autoComplete() && def.rewardChoices().isEmpty()).isEmpty()) {
            return false;
        }
        try {
            return turnIn(quest);
        } catch (RuntimeException e) {
            QuestGuard.report(quest, e);
            return false;
        }
    }

    @Override
    public boolean track(TbId quest) {
        return turn(quest, () -> trackNow(quest));
    }

    private boolean trackNow(TbId quest) {
        QuestRecord record = progress.get(quest).orElse(null);
        if (record == null || (record.state() != QuestState.ACTIVE && record.state() != QuestState.COMPLETED)) {
            return false;
        }
        if (!progress.track(quest)) {
            return false;
        }
        emit(new QuestChange.TrackingChanged(quest, true));
        List<TbId> tracked = progress.tracked();
        for (int i = 0; i < tracked.size() - maxTracked; i++) {
            untrack(tracked.get(i));
        }
        return true;
    }

    @Override
    public boolean untrack(TbId quest) {
        return turn(quest, () -> untrackNow(quest));
    }

    private boolean untrackNow(TbId quest) {
        if (!progress.untrack(quest)) {
            return false;
        }
        emit(new QuestChange.TrackingChanged(quest, false));
        return true;
    }

    @Override
    public List<TbId> tracked() {
        return progress.tracked();
    }

    @Override
    public List<JournalEntry> journal() {
        return QuestJournal.entries(lookup, progress);
    }

    public List<JournalEntry> trackedJournal() {
        return QuestJournal.trackedEntries(lookup, progress);
    }

    @Override
    public Optional<JournalEntry> journalEntry(TbId quest) {
        return QuestJournal.entry(lookup, progress, quest);
    }

    @Override
    public QuestDelta snapshot(TbId quest) {
        return QuestDelta.of(quest, progress.get(quest).orElse(null), progress.isTracked(quest));
    }

    private boolean fail(TbId quest, QuestChange.Reason reason) {
        QuestRecord record = progress.get(quest).orElse(null);
        if (record == null || !record.isOpen()) {
            return false;
        }
        ActionContext ctx = context.get();
        progress.put(quest, record.finish(QuestState.FAILED, ctx.gameTime(), reason.key()));
        emit(new QuestChange.Failed(quest, reason));
        untrack(quest);
        lookup.quest(quest).ifPresent(def -> {
            def.stage(record.stage()).ifPresent(stage -> run(quest, stage.onFail(), ctx));
            run(quest, def.onFail(), ctx);
        });
        return true;
    }

    private boolean checkFailure(QuestDefinition def, ActionContext ctx) {
        QuestRecord record = activeRecord(def.id());
        if (record == null) {
            return false;
        }
        record = ensureRealStart(def, record);
        QuestStage stage = def.stage(record.stage()).orElse(null);
        long nowGame = ctx.gameTime();
        long nowReal = realTime();
        if (def.timeLimit() != null && def.timeLimit().expired(record.startedAt(), record.startedReal(), nowGame, nowReal)) {
            return fail(def.id(), QuestChange.Reason.TIME_LIMIT);
        }
        if (stage != null && stage.timeLimit() != null
                && stage.timeLimit().expired(record.stageStartedAt(), record.stageStartedReal(), nowGame, nowReal)) {
            return fail(def.id(), QuestChange.Reason.TIME_LIMIT);
        }
        if (def.failWhen() != null && QuestGuard.passes(def.id(), def.failWhen(), ctx)) {
            return fail(def.id(), QuestChange.Reason.CONDITION);
        }
        if (stage != null && stage.failIf() != null && QuestGuard.passes(def.id(), stage.failIf(), ctx)) {
            return fail(def.id(), QuestChange.Reason.CONDITION);
        }
        return false;
    }

    private QuestRecord ensureRealStart(QuestDefinition def, QuestRecord record) {
        if (record.startedReal() >= 0 && record.stageStartedReal() >= 0) {
            return record;
        }
        boolean real = def.timeLimit() != null && def.timeLimit().clock() == QuestClock.REAL
                || def.stages().stream().anyMatch(s -> s.timeLimit() != null && s.timeLimit().clock() == QuestClock.REAL);
        if (!real) {
            return record;
        }
        QuestRecord migrated = record.withRealStart(realTime());
        progress.put(def.id(), migrated);
        return migrated;
    }

    private OptionalLong timeLeft(QuestDefinition def, QuestRecord record, ActionContext ctx) {
        long nowGame = ctx.gameTime();
        long nowReal = realTime();
        long best = Long.MAX_VALUE;
        if (def.timeLimit() != null) {
            long startReal = record.startedReal() >= 0 ? record.startedReal() : nowReal;
            best = Math.min(best, def.timeLimit().remaining(record.startedAt(), startReal, nowGame, nowReal));
        }
        QuestStage stage = def.stage(record.stage()).orElse(null);
        if (stage != null && stage.timeLimit() != null) {
            long startReal = record.stageStartedReal() >= 0 ? record.stageStartedReal() : nowReal;
            best = Math.min(best, stage.timeLimit().remaining(record.stageStartedAt(), startReal, nowGame, nowReal));
        }
        return best == Long.MAX_VALUE ? OptionalLong.empty() : OptionalLong.of(Math.max(0, best));
    }

    private Repeatability.Now now(ActionContext ctx) {
        WorldView world = ctx.world();
        long day = world == null ? -1 : world.day();
        long dayTime = world == null ? 0 : world.questDayTime();
        return new Repeatability.Now(ctx.gameTime(), realTime(), day, dayTime);
    }

    private static long day(ActionContext ctx) {
        WorldView world = ctx.world();
        return world == null ? -1 : world.day();
    }

    private List<ObjectiveDefinition> earnedBonuses(QuestDefinition def, QuestRecord record) {
        List<ObjectiveDefinition> result = new ArrayList<>();
        for (QuestStage stage : def.stages()) {
            for (ObjectiveDefinition objective : stage.objectives()) {
                if (objective.hasBonus() && objective.isDone(record.objective(objective.key()))) {
                    result.add(objective);
                }
            }
        }
        return result;
    }

    private boolean applyEvent(QuestDefinition def, QuestEvent event, ActionContext ctx) {
        TbId quest = def.id();
        if (event.targetQuest().isPresent() && !event.targetQuest().get().equals(quest)) {
            return false;
        }
        QuestRecord record = activeRecord(quest);
        QuestStage stage = record == null ? null : def.stage(record.stage()).orElse(null);
        if (stage == null) {
            return false;
        }
        boolean changed = false;
        List<ObjectiveDefinition> objectives = stage.objectives();
        for (int i = 0; i < objectives.size(); i++) {
            record = activeRecord(quest);
            if (record == null || !stage.key().equals(record.stage()) || !stage.accepts(i, record::objective)) {
                break;
            }
            ObjectiveDefinition objective = objectives.get(i);
            int previous = record.objective(objective.key());
            int next = objective.clamp(update(quest, objective, event, previous, ctx));
            if (next != previous) {
                setObjective(quest, record, objective, previous, next);
                changed = true;
            }
        }
        return changed;
    }

    private static int update(TbId quest, ObjectiveDefinition objective, QuestEvent event, int previous, ActionContext ctx) {
        try {
            return objective.logic().update(event, previous, objective.required(), ctx);
        } catch (RuntimeException e) {
            QuestGuard.report(quest, e);
            return previous;
        }
    }

    private void settle(QuestDefinition def, ActionContext ctx) {
        int guard = def.stages().size() + 1;
        for (int i = 0; i < guard; i++) {
            QuestRecord record = activeRecord(def.id());
            QuestStage stage = record == null ? null : def.stage(record.stage()).orElse(null);
            if (stage == null || leaving.contains(new StageRef(def.id(), stage.key())) || !stage.isComplete(record::objective)) {
                return;
            }
            advance(def, ctx);
            applyEvent(def, QuestEvent.POLL, ctx);
        }
    }

    private void advance(QuestDefinition def, ActionContext ctx) {
        QuestRecord record = activeRecord(def.id());
        QuestStage stage = record == null ? null : def.stage(record.stage()).orElse(null);
        if (stage == null) {
            return;
        }
        StageRef ref = new StageRef(def.id(), stage.key());
        if (leaving.add(ref)) {
            try {
                run(def.id(), stage.onComplete(), ctx);
            } finally {
                leaving.remove(ref);
            }
        }
        QuestRecord after = activeRecord(def.id());
        if (after == null || !stage.key().equals(after.stage())) {
            return;
        }
        Optional<String> next = def.nextStage(stage.key(), ctx);
        if (next.isPresent()) {
            enterStage(def, next.get());
        } else {
            markCompleted(def, ctx);
        }
    }

    private void enterStage(QuestDefinition def, String stageKey) {
        QuestRecord record = progress.get(def.id()).orElseThrow();
        List<String> reset = new ArrayList<>();
        def.stage(stageKey).ifPresent(s -> s.objectives().forEach(o -> reset.add(o.key())));
        progress.put(def.id(), record.enterStage(stageKey, reset, context.get().gameTime(), realTime()));
        emit(new QuestChange.StageChanged(def.id(), record.stage(), stageKey));
    }

    private void markCompleted(QuestDefinition def, ActionContext ctx) {
        QuestRecord record = progress.get(def.id()).orElseThrow();
        progress.put(def.id(), record.finish(QuestState.COMPLETED, ctx.gameTime()));
        emit(new QuestChange.Completed(def.id()));
        if (def.autoComplete()) {
            turnIn(def.id());
        }
    }

    private void setObjective(TbId quest, QuestRecord record, ObjectiveDefinition objective, int previous, int next) {
        progress.put(quest, record.withObjective(objective.key(), next));
        emit(new QuestChange.ObjectiveProgressed(quest, objective.key(), previous, next, objective.required()));
    }

    private static List<ObjectiveDefinition> finishedEarlier(QuestDefinition def, QuestRecord record) {
        List<ObjectiveDefinition> result = new ArrayList<>();
        for (QuestStage stage : def.stages()) {
            if (!stage.key().equals(record.stage())) {
                for (ObjectiveDefinition objective : handedIn(stage, record)) {
                    if (objective.isDone(record.objective(objective.key()))) {
                        result.add(objective);
                    }
                }
            }
        }
        return result;
    }

    private static List<ObjectiveDefinition> requiredObjectives(QuestDefinition def, QuestRecord record) {
        return def.stage(record.stage()).map(stage -> handedIn(stage, record)).orElse(List.of());
    }

    private static List<ObjectiveDefinition> handedIn(QuestStage stage, QuestRecord record) {
        List<ObjectiveDefinition> result = new ArrayList<>();
        Map<String, Integer> taken = new HashMap<>();
        for (ObjectiveDefinition objective : stage.objectives()) {
            if (objective.optional()) {
                continue;
            }
            if (!objective.grouped()) {
                result.add(objective);
                continue;
            }
            int need = stage.group(objective.group()).map(ObjectiveGroup::need).orElse(0);
            int count = taken.getOrDefault(objective.group(), 0);
            if (count < need && objective.isDone(record.objective(objective.key()))) {
                result.add(objective);
                taken.put(objective.group(), count + 1);
            }
        }
        return result;
    }

    private QuestRecord activeRecord(TbId quest) {
        return progress.get(quest).filter(r -> r.state() == QuestState.ACTIVE).orElse(null);
    }

    private void run(TbId quest, List<Action> actions, ActionContext ctx) {
        if (actions.isEmpty()) {
            return;
        }
        if (cascadeDepth == 0) {
            cascadeRuns = 0;
        }
        if (cascadeDepth >= MAX_CASCADE_DEPTH || cascadeRuns >= MAX_CASCADE_RUNS) {
            QuestGuard.report(quest, new IllegalStateException("Its actions start each other without end; the rest were skipped"));
            return;
        }
        cascadeDepth++;
        cascadeRuns++;
        try {
            for (Action action : actions) {
                try {
                    RunningActions.execute(action, ctx);
                } catch (RuntimeException e) {
                    QuestGuard.report(quest, e);
                }
            }
        } finally {
            cascadeDepth--;
        }
    }

    private boolean turn(TbId quest, BooleanSupplier body) {
        return turn(() -> within(quest, body));
    }

    private boolean within(TbId quest, BooleanSupplier body) {
        boolean[] result = {false};
        listener.within(quest, () -> result[0] = body.getAsBoolean());
        return result[0];
    }

    private boolean turn(BooleanSupplier body) {
        boolean[] result = {false};
        listener.turn(() -> result[0] = body.getAsBoolean());
        return result[0];
    }

    private void emit(QuestChange change) {
        listener.onChange(change, snapshot(change.quest()));
    }
}
