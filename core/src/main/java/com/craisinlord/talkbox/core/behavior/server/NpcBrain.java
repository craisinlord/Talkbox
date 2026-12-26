package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.PatrolSpec;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class NpcBrain {
    public static final int IDLE_THINK_TICKS = 20;
    public static final int DIRECTIVE_THINK_TICKS = 5;
    public static final double ARRIVE_DISTANCE = 1.5;
    public static final double DISPLACED_DISTANCE = 3.0;
    public static final int MAX_FAILURES = 3;
    public static final int NO_PROGRESS_TICKS = 600;
    public static final int FREE_STALLS = 3;
    public static final int STALL_DELAY_TICKS = 20;
    public static final int MAX_STALL_DELAY_TICKS = 100;
    public static final double STALL_STEP = 0.5;
    public static final double SAME_GOAL = 1.0;
    public static final double PROGRESS_STEP = 1.0;
    public static final double PLAYER_NEAR = 16.0;
    public static final int SLEEP_EMOTE_INTERVAL = 200;
    public static final int SLEEP_EMOTE_TICKS = 60;
    public static final double CATCH_UP_DISTANCE = 24.0;
    public static final int FOLLOW_OFFLINE_TICKS = 1_200;
    public static final double WAYPOINT_DISTANCE = 1.5;
    public static final int ALLY_TRAVEL_RETRY_TICKS = 40;
    public static final String SLEEP_EMOTE = "sleep";
    private static final int MAX_PLACE_DEPTH = 8;

    public enum Phase { TRAVEL, ACTIVE, RETURNING, PAUSED }

    private NpcHandle handle;
    private final MotionStage.NpcBody body;
    private BehaviorPlan plan;
    private PlaceRef.Point spawnHome;
    private PlaceRef.Point customHome;
    private IdleOverride override;
    private Directive directive;
    private int waypoint;
    private boolean waiting;
    private long offlineSince = -1;
    private boolean lostSignaled;
    private SchedulePlanner.Plan current;
    private Vec3 target;
    private Vec3 wanderCenter;
    private Phase phase = Phase.TRAVEL;
    private int patrolIndex;
    private int patrolStep = 1;
    private long pauseUntil;
    private int failures;
    private long progressSince;
    private double bestDistance = Double.MAX_VALUE;
    private long nextThink;
    private Vec3 moveGoal;
    private Vec3 moveFrom;
    private int stalls;
    private long nextMove;
    private boolean moved;
    private boolean talking;
    private long lastEmote = Long.MIN_VALUE / 2;
    private String appliedPose;
    private boolean wanderApplied;
    private boolean held;
    private long lastSeen;
    private boolean untracked;
    private boolean dirty;
    private boolean allyEngaged;
    private long allyTravelAt = Long.MIN_VALUE / 2;

    public NpcBrain(NpcHandle handle, BehaviorPlan plan, MotionStage.NpcBody body) {
        this.handle = Objects.requireNonNull(handle, "handle");
        this.plan = Objects.requireNonNull(plan, "plan");
        this.body = Objects.requireNonNull(body, "body");
    }

    public NpcHandle handle() {
        return handle;
    }

    public boolean reloadedAs(NpcHandle fresh) {
        return fresh.networkId() >= 0 && fresh.networkId() != handle.networkId();
    }

    public void reattach(NpcHandle fresh, long now) {
        boolean firstEntity = handle.networkId() < 0;
        handle = fresh;
        if (firstEntity) {
            return;
        }
        appliedPose = null;
        wanderApplied = false;
        held = false;
        phase = Phase.TRAVEL;
        nextThink = now;
        resetStuck(now);
    }

    public BehaviorPlan plan() {
        return plan;
    }

    public MotionStage.NpcBody body() {
        return body;
    }

    public Phase phase() {
        return directive != null ? Phase.PAUSED : phase;
    }

    public Directive directive() {
        return directive;
    }

    public IdleOverride override() {
        return override;
    }

    public boolean isTalking() {
        return talking;
    }

    public long lastSeen() {
        return lastSeen;
    }

    public void seen(long now) {
        lastSeen = now;
    }

    public boolean untracked() {
        return untracked;
    }

    public void markUntracked() {
        untracked = true;
    }

    public void markTracked() {
        untracked = false;
    }

    public boolean consumeDirty() {
        boolean was = dirty;
        dirty = false;
        return was;
    }

    public PlaceRef.Point spawnHome() {
        return spawnHome;
    }

    public PlaceRef.Point customHome() {
        return customHome;
    }

    public Optional<PlaceRef.Point> home() {
        if (customHome != null) {
            return Optional.of(customHome);
        }
        if (!plan.home().isSpawn()) {
            return Optional.of(plan.home().point());
        }
        return Optional.ofNullable(spawnHome);
    }

    public void captureHome(Vec3 pos, TbId dimension) {
        if (spawnHome == null && pos != null) {
            spawnHome = ShipFrames.anchor(pos, dimension);
            dirty = true;
        }
    }

    public void restoreHomes(PlaceRef.Point spawn, PlaceRef.Point custom) {
        this.spawnHome = spawn;
        this.customHome = custom;
    }

    public void setCustomHome(PlaceRef.Point home) {
        this.customHome = home;
        this.current = null;
        this.dirty = true;
    }

    public void restoreOverride(IdleOverride restored) {
        this.override = restored;
    }

    public void setOverride(IdleOverride replacement, long now) {
        this.override = replacement;
        this.current = null;
        this.nextThink = now;
        this.dirty = true;
    }

    public void replan(BehaviorPlan replacement, long now, MotionStage stage) {
        this.plan = Objects.requireNonNull(replacement, "replacement");
        leaveActivity(stage);
        this.current = null;
        this.nextThink = next(now, IDLE_THINK_TICKS);
    }

    private long next(long now, int interval) {
        return now + interval - Math.floorMod(now + handle.handle().hashCode(), (long) interval);
    }

    public boolean isDue(long now) {
        return now >= nextThink;
    }

    public long dueAt() {
        return nextThink;
    }

    public boolean takeMoved() {
        boolean was = moved;
        moved = false;
        return was;
    }

    public void setTalking(boolean value, long now) {
        this.talking = value;
        if (!value) {
            nextThink = now;
            if (directive == null) {
                current = null;
            }
        }
    }

    public void setDirective(Directive replacement, long now, MotionStage stage) {
        leaveActivity(stage);
        if (directive != null) {
            stage.stopNpc(handle);
        }
        this.directive = replacement;
        this.waypoint = 0;
        this.waiting = false;
        this.offlineSince = -1;
        this.lostSignaled = false;
        this.current = null;
        this.nextThink = now;
        resetStuck(now);
        this.dirty = true;
    }

    public void restoreDirective(Directive restored, int waypoint) {
        this.directive = restored;
        this.waypoint = restored instanceof Directive.Lead lead ? Math.min(waypoint, lead.waypoints().size() - 1) : 0;
        this.current = null;
    }

    public void stop(Then then, long now, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        boolean wasAlly = directive instanceof Directive.Ally;
        directive = null;
        endAlly(env);
        if (wasAlly && then != Then.STAY && returnAcrossDimensions(env)) {
            current = null;
            nextThink = now;
            dirty = true;
            return;
        }
        leaveActivity(stage);
        stage.stopNpc(handle);
        applyThen(then, stage.npcPosition(handle).orElse(null), now, env);
        current = null;
        nextThink = now;
        dirty = true;
    }

    public void release(MotionStage stage) {
        leaveActivity(stage);
        if (directive != null) {
            stage.stopNpc(handle);
        }
    }

    public void think(long now, BehaviorEnvironment env) {
        if (now < nextThink) {
            return;
        }
        MotionStage stage = env.stage();
        Optional<Vec3> found = stage.npcPosition(handle);
        if (found.isEmpty()) {
            nextThink = next(now, IDLE_THINK_TICKS);
            return;
        }
        Vec3 pos = found.get();
        if (allyEngaged && !(directive instanceof Directive.Ally)) {
            endAlly(env);
        }
        if (directive == null && (env.isFighting(handle) || stage.npcPiloting(handle))) {
            if (held || appliedPose != null || wanderApplied) {
                leaveActivity(stage);
                current = null;
                dirty = true;
            }
            nextThink = next(now, IDLE_THINK_TICKS);
            return;
        }
        if (directive != null) {
            nextThink = next(now, DIRECTIVE_THINK_TICKS);
            if (talking && !(directive instanceof Directive.WalkTo)) {
                return;
            }
            thinkDirective(now, pos, env);
            return;
        }
        nextThink = next(now, IDLE_THINK_TICKS);
        if (talking) {
            return;
        }
        thinkIdle(now, pos, env);
    }

    public void catchUp(long now, BehaviorEnvironment env) {
        if (directive != null) {
            return;
        }
        MotionStage stage = env.stage();
        Optional<Vec3> found = stage.npcPosition(handle);
        if (found.isEmpty()) {
            return;
        }
        SchedulePlanner.Plan next = choose(now, env);
        if (!drives(next) || next.activity() instanceof Activity.Vanilla) {
            return;
        }
        Vec3 goal;
        if (next.activity() instanceof Activity.Patrol patrol) {
            goal = resolve(patrol.spec().points().get(Math.min(patrolIndex, patrol.spec().points().size() - 1)), null, env).orElse(null);
        } else {
            goal = resolve(next.at(), null, env).orElse(null);
        }
        Vec3 pos = found.get();
        if (goal == null || pos.distanceTo(goal) <= CATCH_UP_DISTANCE) {
            return;
        }
        if (!env.playerNear(handle, pos, PLAYER_NEAR) && !env.playerNear(handle, goal, PLAYER_NEAR)) {
            leaveActivity(stage);
            stage.teleportNpc(handle, goal);
            current = null;
            nextThink = now;
        }
    }

    public NpcStatus status() {
        String activity;
        UUID player = null;
        if (directive instanceof Directive.Ally ally) {
            activity = NpcStatus.ALLY;
            player = ally.player();
        } else if (directive instanceof Directive.Follow follow) {
            activity = NpcStatus.FOLLOW;
            player = follow.player();
        } else if (directive instanceof Directive.Lead lead) {
            activity = NpcStatus.LEAD;
            player = lead.player();
        } else if (directive instanceof Directive.WalkTo walk) {
            activity = walk.home() ? NpcStatus.HOME : NpcStatus.WALK;
            player = walk.player();
        } else if (current == null) {
            activity = activityName(plan.idle());
        } else if (phase != Phase.ACTIVE && !(current.activity() instanceof Activity.Patrol) && !(current.activity() instanceof Activity.Vanilla)
                && drives(current)) {
            activity = current.at() instanceof PlaceRef.Home ? NpcStatus.HOME : NpcStatus.WALK;
        } else {
            activity = activityName(current.activity());
        }
        return new NpcStatus(handle.npc(), handle.handle(), activity, current == null ? null : current.blockId(), player);
    }

    private static String activityName(Activity activity) {
        return activity instanceof Activity.Vanilla ? Activity.STAND : activity.name();
    }

    public Optional<Vec3> resolve(PlaceRef place, UUID player, BehaviorEnvironment env) {
        return resolve(place, player, env, 0);
    }

    private Optional<Vec3> resolve(PlaceRef place, UUID player, BehaviorEnvironment env, int depth) {
        if (place == null || depth > MAX_PLACE_DEPTH) {
            return Optional.empty();
        }
        MotionStage stage = env.stage();
        if (place instanceof PlaceRef.Point point) {
            return sameDimension(point.dimension(), stage) ? pointPos(point, stage) : Optional.empty();
        }
        if (place instanceof PlaceRef.Named named) {
            return resolve(plan.places().get(named.name()), player, env, depth + 1);
        }
        if (place instanceof PlaceRef.Home) {
            return home().filter(home -> sameDimension(home.dimension(), stage)).flatMap(home -> pointPos(home, stage));
        }
        if (place instanceof PlaceRef.Here) {
            return stage.npcPosition(handle);
        }
        if (place instanceof PlaceRef.Player) {
            if (player == null || !env.isOnline(player) || !samePlayerDimension(player, stage)) {
                return Optional.empty();
            }
            return Optional.of(stage.playerPosition(player));
        }
        if (place instanceof PlaceRef.Relative relative) {
            return resolve(relative.base(), player, env, depth + 1).map(base -> base.add(relative.offset()));
        }
        return Optional.empty();
    }

    private Optional<Vec3> pointPos(PlaceRef.Point point, MotionStage stage) {
        return ShipFrames.resolve(point, stage.npcDimension(handle).orElse(null));
    }

    public Optional<TbId> dimension(MotionStage stage) {
        return stage.npcDimension(handle);
    }

    private boolean sameDimension(TbId dimension, MotionStage stage) {
        if (dimension == null) {
            return true;
        }
        Optional<TbId> mine = stage.npcDimension(handle);
        return mine.isEmpty() || mine.get().equals(dimension);
    }

    private boolean samePlayerDimension(UUID player, MotionStage stage) {
        Optional<TbId> mine = stage.npcDimension(handle);
        Optional<TbId> theirs = stage.playerDimension(player);
        return mine.isEmpty() || theirs.isEmpty() || mine.get().equals(theirs.get());
    }

    private SchedulePlanner.Plan choose(long now, BehaviorEnvironment env) {
        SchedulePlanner.Plan scheduled = scheduled(env);
        if (override != null) {
            if (override.expired(now, scheduled.blockId())) {
                override = null;
                dirty = true;
            } else {
                return new SchedulePlanner.Plan(scheduled.blockId(), override.at(), override.activity());
            }
        }
        return scheduled;
    }

    private SchedulePlanner.Plan scheduled(BehaviorEnvironment env) {
        if (plan.schedule().isEmpty()) {
            return new SchedulePlanner.Plan(null, plan.idleAt(), plan.idle());
        }
        BehaviorEnvironment.NpcClock clock = env.clock(handle);
        return SchedulePlanner.plan(plan, clock.timeOfDay(), clock.day(), clock.test());
    }

    private boolean onShip(PlaceRef place, int depth) {
        if (place == null || depth > MAX_PLACE_DEPTH) {
            return false;
        }
        if (place instanceof PlaceRef.Point point) {
            return point.onShip();
        }
        if (place instanceof PlaceRef.Named named) {
            return onShip(plan.places().get(named.name()), depth + 1);
        }
        if (place instanceof PlaceRef.Relative relative) {
            return onShip(relative.base(), depth + 1);
        }
        return place instanceof PlaceRef.Home && home().filter(PlaceRef.Point::onShip).isPresent();
    }

    private boolean drives(SchedulePlanner.Plan next) {
        if (body == MotionStage.NpcBody.TALKBOX_NPC) {
            return true;
        }
        return plan.idleExplicit() || !next.isDefault() || override != null;
    }

    private void thinkIdle(long now, Vec3 pos, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        SchedulePlanner.Plan next = choose(now, env);
        if (!next.equals(current)) {
            leaveActivity(stage);
            current = next;
            target = null;
            phase = Phase.TRAVEL;
            patrolIndex = 0;
            patrolStep = 1;
            pauseUntil = 0;
            resetStuck(now);
        }
        if (!drives(current) || current.activity() instanceof Activity.Vanilla) {
            return;
        }
        Activity activity = current.activity();
        if (activity instanceof Activity.Patrol patrol) {
            phase = Phase.ACTIVE;
            thinkPatrol(now, pos, patrol.spec(), env);
            return;
        }
        if (target == null) {
            target = resolve(current.at(), null, env).orElse(pos);
        } else if (onShip(current.at(), 0)) {
            target = resolve(current.at(), null, env).orElse(target);
        }
        double distance = pos.distanceTo(target);
        if (phase == Phase.ACTIVE) {
            if (distance > displacedDistance(activity, current.at())) {
                leaveActivity(stage);
                phase = Phase.RETURNING;
                resetStuck(now);
            } else {
                if (wanderApplied && wanderCenter.distanceTo(target) >= SAME_GOAL) {
                    applyActivity(activity, target, stage);
                }
                if (activity instanceof Activity.Sleep) {
                    sleepEmote(now, pos, env);
                }
                return;
            }
        }
        if (distance <= arriveDistance(activity)) {
            stage.stopNpc(handle);
            applyActivity(activity, target, stage);
            phase = Phase.ACTIVE;
            resetStuck(now);
            return;
        }
        travel(now, pos, target, plan.speed(), env);
    }

    private static double arriveDistance(Activity activity) {
        if (activity instanceof Activity.Wander wander) {
            return Math.max(ARRIVE_DISTANCE, wander.radius());
        }
        return ARRIVE_DISTANCE;
    }

    private double displacedDistance(Activity activity, PlaceRef at) {
        if (activity instanceof Activity.Wander wander) {
            return at instanceof PlaceRef.Home ? Math.max(plan.homeRadius(), wander.radius())
                    : Math.max(BehaviorPlan.MIN_HOME_RADIUS, wander.radius() + BehaviorPlan.HOME_RADIUS_MARGIN);
        }
        return DISPLACED_DISTANCE;
    }

    private void thinkPatrol(long now, Vec3 pos, PatrolSpec spec, BehaviorEnvironment env) {
        if (now < pauseUntil) {
            return;
        }
        List<PlaceRef> points = spec.points();
        if (points.isEmpty()) {
            return;
        }
        patrolIndex = Math.min(patrolIndex, points.size() - 1);
        Optional<Vec3> point = resolve(points.get(patrolIndex), null, env);
        if (point.isEmpty()) {
            advancePatrol(spec);
            resetStuck(now);
            return;
        }
        double distance = pos.distanceTo(point.get());
        if (distance <= ARRIVE_DISTANCE) {
            env.stage().stopNpc(handle);
            pauseUntil = now + pause(spec, env);
            advancePatrol(spec);
            resetStuck(now);
            return;
        }
        progress(now, distance);
        move(now, pos, point.get(), spec.speed(), env.stage());
        if (failures >= MAX_FAILURES || now - progressSince >= NO_PROGRESS_TICKS) {
            env.debug("Talkbox behavior: " + handle.npc() + " skips unreachable patrol point " + points.get(patrolIndex));
            advancePatrol(spec);
            resetStuck(now);
        }
    }

    private static int pause(PatrolSpec spec, BehaviorEnvironment env) {
        if (spec.pauseMaxTicks() <= spec.pauseMinTicks()) {
            return spec.pauseMinTicks();
        }
        return spec.pauseMinTicks() + env.random().nextInt(spec.pauseMaxTicks() - spec.pauseMinTicks() + 1);
    }

    private void advancePatrol(PatrolSpec spec) {
        int size = spec.points().size();
        if (size <= 1) {
            patrolIndex = 0;
            return;
        }
        if (spec.mode() == PatrolSpec.Mode.LOOP) {
            patrolIndex = (patrolIndex + 1) % size;
            return;
        }
        int next = patrolIndex + patrolStep;
        if (next < 0 || next >= size) {
            patrolStep = -patrolStep;
            next = patrolIndex + patrolStep;
        }
        patrolIndex = next;
    }

    public int patrolIndex() {
        return patrolIndex;
    }

    private void sleepEmote(long now, Vec3 pos, BehaviorEnvironment env) {
        if (now - lastEmote >= SLEEP_EMOTE_INTERVAL && env.playerNear(handle, pos, PLAYER_NEAR)) {
            env.emote(handle, SLEEP_EMOTE, SLEEP_EMOTE_TICKS);
            lastEmote = now;
        }
    }

    private boolean travel(long now, Vec3 pos, Vec3 goal, double speed, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        progress(now, pos.distanceTo(goal));
        move(now, pos, goal, speed, stage);
        boolean stuck = failures >= MAX_FAILURES || now - progressSince >= NO_PROGRESS_TICKS;
        if (stuck && !env.playerNear(handle, pos, PLAYER_NEAR) && !env.playerNear(handle, goal, PLAYER_NEAR)) {
            stage.teleportNpc(handle, goal);
            resetStuck(now);
            return true;
        }
        return false;
    }

    private void move(long now, Vec3 pos, Vec3 goal, double speed, MotionStage stage) {
        boolean sameGoal = moveGoal != null && moveGoal.distanceTo(goal) < SAME_GOAL;
        if (!sameGoal) {
            stalls = 0;
        } else if (now < nextMove && pos.distanceTo(moveFrom) < STALL_STEP) {
            return;
        } else {
            stalls = pos.distanceTo(moveFrom) < STALL_STEP ? stalls + 1 : 0;
        }
        moveGoal = goal;
        moveFrom = pos;
        nextMove = stalls < FREE_STALLS ? now : now + Math.min(MAX_STALL_DELAY_TICKS, (long) STALL_DELAY_TICKS * (stalls - FREE_STALLS + 1));
        moved = true;
        if (!stage.tryMoveNpc(handle, goal, speed)) {
            failures++;
        }
    }

    private void progress(long now, double distance) {
        if (distance < bestDistance - PROGRESS_STEP || bestDistance == Double.MAX_VALUE) {
            bestDistance = distance;
            progressSince = now;
        }
    }

    private void resetStuck(long now) {
        failures = 0;
        stalls = 0;
        moveGoal = null;
        bestDistance = Double.MAX_VALUE;
        progressSince = now;
    }

    private void applyActivity(Activity activity, Vec3 at, MotionStage stage) {
        if (activity instanceof Activity.Wander wander) {
            if (wander.radius() > 0) {
                stage.setWanderArea(handle, at, (int) Math.ceil(wander.radius()), wander.speed());
                wanderApplied = true;
                wanderCenter = at;
            }
            return;
        }
        if (activity instanceof Activity.Sit) {
            setPose(Activity.SIT, stage);
            hold(true, stage);
            return;
        }
        if (activity instanceof Activity.Sleep) {
            setPose(Activity.SLEEP, stage);
            hold(true, stage);
            return;
        }
        if (activity instanceof Activity.Stand stand) {
            if (stand.pose() != null) {
                setPose(stand.pose(), stage);
            }
            hold(true, stage);
        }
    }

    private void setPose(String pose, MotionStage stage) {
        if (body == MotionStage.NpcBody.TALKBOX_NPC) {
            stage.setBehaviorPose(handle, pose);
            appliedPose = pose;
        }
    }

    private void hold(boolean value, MotionStage stage) {
        stage.holdNpc(handle, value);
        held = value;
    }

    private void leaveActivity(MotionStage stage) {
        if (appliedPose != null) {
            stage.setBehaviorPose(handle, null);
            appliedPose = null;
        }
        if (wanderApplied) {
            stage.setWanderArea(handle, Vec3.ZERO, 0, 0);
            wanderApplied = false;
        }
        if (held) {
            stage.holdNpc(handle, false);
            held = false;
        }
        phase = Phase.TRAVEL;
    }

    public String appliedPose() {
        return appliedPose;
    }

    public boolean wanderApplied() {
        return wanderApplied;
    }

    public boolean held() {
        return held;
    }

    private void thinkDirective(long now, Vec3 pos, BehaviorEnvironment env) {
        if (directive instanceof Directive.WalkTo walk) {
            thinkWalk(now, pos, walk, env);
        } else if (directive instanceof Directive.Ally ally) {
            thinkAlly(now, pos, ally, env);
        } else if (directive instanceof Directive.Follow follow) {
            thinkFollow(now, pos, follow, env);
        } else if (directive instanceof Directive.Lead lead) {
            thinkLead(now, pos, lead, env);
        }
    }

    private void thinkWalk(long now, Vec3 pos, Directive.WalkTo walk, BehaviorEnvironment env) {
        Vec3 goal = walk.home() && onShip(PlaceRef.HOME, 0) ? resolve(PlaceRef.HOME, null, env).orElse(walk.target()) : walk.target();
        if (pos.distanceTo(goal) <= ARRIVE_DISTANCE) {
            env.stage().stopNpc(handle);
            finishDirective(now);
            applyThen(walk.then(), goal, now, env);
            env.signal(new DirectiveSignal(handle, DirectiveSignal.Kind.ARRIVED, walk.player(), walk.awaitEvent(), null));
            return;
        }
        travel(now, pos, goal, walk.speed(), env);
    }

    private void thinkFollow(long now, Vec3 pos, Directive.Follow follow, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        if (follow.untilTick() > 0 && now >= follow.untilTick()) {
            stage.stopNpc(handle);
            finishDirective(now);
            return;
        }
        UUID player = follow.player();
        if (!env.isOnline(player)) {
            if (offlineSince < 0) {
                offlineSince = now;
                stage.stopNpc(handle);
                signalLost(follow, env);
            }
            if (now - offlineSince > FOLLOW_OFFLINE_TICKS) {
                finishDirective(now);
            }
            return;
        }
        offlineSince = -1;
        if (!samePlayerDimension(player, stage)) {
            stage.stopNpc(handle);
            signalLost(follow, env);
            return;
        }
        lostSignaled = false;
        Vec3 at = stage.playerPosition(player);
        double distance = pos.distanceTo(at);
        if (distance > follow.teleportDistance()) {
            stage.teleportNpc(handle, behind(at, pos, follow.distance()));
        } else if (distance > follow.distance() + 1) {
            move(now, pos, at, follow.speed(), stage);
        } else if (distance < follow.distance()) {
            stage.stopNpc(handle);
        }
    }

    private void signalLost(Directive.Follow follow, BehaviorEnvironment env) {
        signalLost(follow.player(), env);
    }

    private void signalLost(UUID player, BehaviorEnvironment env) {
        if (!lostSignaled) {
            lostSignaled = true;
            env.signal(new DirectiveSignal(handle, DirectiveSignal.Kind.FOLLOW_LOST, player, null, null));
        }
    }

    public boolean allyEngaged() {
        return allyEngaged;
    }

    public void endAlly(BehaviorEnvironment env) {
        if (allyEngaged) {
            allyEngaged = false;
            env.allyEnded(handle);
        }
    }

    private void thinkAlly(long now, Vec3 pos, Directive.Ally ally, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        if (ally.untilTick() > 0 && now >= ally.untilTick()) {
            stage.stopNpc(handle);
            finishDirective(now);
            endAlly(env);
            returnAcrossDimensions(env);
            return;
        }
        UUID player = ally.player();
        if (!env.isOnline(player)) {
            if (offlineSince < 0) {
                offlineSince = now;
                stage.stopNpc(handle);
                signalLost(player, env);
            }
            if (now - offlineSince > FOLLOW_OFFLINE_TICKS) {
                finishDirective(now);
                endAlly(env);
                returnAcrossDimensions(env);
            }
            return;
        }
        offlineSince = -1;
        if (!allyEngaged) {
            allyEngaged = true;
            env.allyEngaged(handle, player, ally.distance());
        }
        Vec3 at = stage.playerPosition(player);
        if (!samePlayerDimension(player, stage)) {
            if (!ally.crossDimensions()) {
                stage.stopNpc(handle);
                signalLost(player, env);
                return;
            }
            Optional<TbId> theirs = stage.playerDimension(player);
            if (theirs.isPresent() && now - allyTravelAt >= ALLY_TRAVEL_RETRY_TICKS) {
                allyTravelAt = now;
                if (env.travel(handle, theirs.get(), behind(at, at.add(new Vec3(ally.distance(), 0, 0)), ally.distance()))) {
                    lostSignaled = false;
                }
            }
            return;
        }
        lostSignaled = false;
        double distance = pos.distanceTo(at);
        if (distance > ally.teleportDistance()) {
            stage.teleportNpc(handle, behind(at, pos, ally.distance()));
            return;
        }
        if (env.isFighting(handle)) {
            return;
        }
        if (distance > ally.distance() + 1) {
            move(now, pos, at, ally.speed(), stage);
        } else if (distance < ally.distance()) {
            stage.stopNpc(handle);
        }
    }

    private boolean returnAcrossDimensions(BehaviorEnvironment env) {
        Optional<PlaceRef.Point> home = home();
        Optional<TbId> mine = env.stage().npcDimension(handle);
        if (home.isEmpty() || home.get().onShip() || home.get().dimension() == null || mine.isEmpty() || mine.get().equals(home.get().dimension())) {
            return false;
        }
        return env.travel(handle, home.get().dimension(), home.get().pos());
    }

    static Vec3 behind(Vec3 player, Vec3 npc, double distance) {
        Vec3 away = npc.subtract(player);
        Vec3 flat = new Vec3(away.x(), 0, away.z());
        double length = flat.length();
        if (length < 1.0E-6) {
            return player.add(new Vec3(distance, 0, 0));
        }
        return player.add(flat.scale(distance / length));
    }

    private void thinkLead(long now, Vec3 pos, Directive.Lead lead, BehaviorEnvironment env) {
        MotionStage stage = env.stage();
        if (lead.giveUpTick() > 0 && now >= lead.giveUpTick()) {
            stage.stopNpc(handle);
            finishDirective(now);
            applyThen(lead.then(), pos, now, env);
            env.signal(new DirectiveSignal(handle, DirectiveSignal.Kind.LEAD_GAVE_UP, lead.player(), null, lead.onGiveUp()));
            return;
        }
        UUID player = lead.player();
        boolean present = env.isOnline(player) && samePlayerDimension(player, stage);
        Vec3 playerPos = present ? stage.playerPosition(player) : null;
        double playerDistance = present ? pos.distanceTo(playerPos) : Double.MAX_VALUE;
        if (pos.distanceTo(lead.destination()) <= lead.arriveDistance() && playerDistance <= lead.waitDistance()) {
            stage.stopNpc(handle);
            finishDirective(now);
            applyThen(lead.then(), pos, now, env);
            env.signal(new DirectiveSignal(handle, DirectiveSignal.Kind.LEAD_ARRIVED, player, null, lead.onArrive()));
            return;
        }
        if (waiting) {
            if (playerDistance <= lead.resumeDistance()) {
                waiting = false;
                resetStuck(now);
            } else {
                if (playerPos != null) {
                    stage.lookNpc(handle, playerPos);
                }
                return;
            }
        } else if (playerDistance > lead.waitDistance()) {
            waiting = true;
            stage.stopNpc(handle);
            if (playerPos != null) {
                stage.lookNpc(handle, playerPos);
            }
            env.signal(new DirectiveSignal(handle, DirectiveSignal.Kind.LEAD_WAITING, player, null, null));
            return;
        }
        List<Vec3> points = lead.waypoints();
        while (waypoint < points.size() - 1 && pos.distanceTo(points.get(waypoint)) <= WAYPOINT_DISTANCE) {
            waypoint++;
            dirty = true;
        }
        Vec3 next = points.get(waypoint);
        if (waypoint == points.size() - 1 && pos.distanceTo(next) <= lead.arriveDistance()) {
            stage.stopNpc(handle);
            if (playerPos != null) {
                stage.lookNpc(handle, playerPos);
            }
            return;
        }
        travel(now, pos, next, lead.speed(), env);
    }

    public boolean isWaiting() {
        return waiting;
    }

    public int waypoint() {
        return waypoint;
    }

    private void finishDirective(long now) {
        directive = null;
        current = null;
        phase = Phase.TRAVEL;
        nextThink = now + IDLE_THINK_TICKS;
        dirty = true;
    }

    private void applyThen(Then then, Vec3 at, long now, BehaviorEnvironment env) {
        if (then == Then.HOME) {
            Optional<Vec3> home = resolve(PlaceRef.HOME, null, env);
            if (home.isPresent()) {
                setDirective(new Directive.WalkTo(home.get(), plan.speed(), Then.STAY, null, null, true), now, env.stage());
                override = null;
                return;
            }
            then = Then.RESUME;
        }
        if (then == Then.RESUME || at == null) {
            override = null;
            dirty = true;
            return;
        }
        TbId dimension = env.stage().npcDimension(handle).orElse(null);
        override = new IdleOverride(Activity.STANDING, ShipFrames.anchor(at, dimension), 0, true, scheduled(env).blockId());
        dirty = true;
    }
}
