package com.craisinlord.talkbox.core.behavior.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.LeadRequest;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.behavior.load.BehaviorParser;
import com.craisinlord.talkbox.core.load.parse.LogicReader;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.ParseContext;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class BehaviorService {
    public static final int TRACK_TICKS = 100;
    public static final int DROP_UNTRACKED_TICKS = 12_000;
    public static final String DEFAULT_IDLE = "default";
    public static final int IDLE_PATHS_PER_TICK = 10;

    private final BehaviorEnvironment env;
    private final Map<String, NpcBrain> brains = new LinkedHashMap<>();

    public BehaviorService(BehaviorEnvironment env) {
        this.env = Objects.requireNonNull(env, "env");
    }

    public Optional<NpcBrain> brain(String entity) {
        return Optional.ofNullable(brains.get(entity));
    }

    public Collection<NpcBrain> brains() {
        return List.copyOf(brains.values());
    }

    public void seen(Collection<NpcHandle> handles) {
        long now = env.gameTime();
        for (NpcHandle handle : handles) {
            if (handle.kind() != NpcHandle.Kind.ENTITY) {
                continue;
            }
            NpcBrain brain = obtain(handle);
            if (brain == null) {
                continue;
            }
            brain.seen(now);
            if (brain.reloadedAs(handle)) {
                brain.reattach(handle, now);
            }
            if (brain.untracked()) {
                brain.markTracked();
                brain.catchUp(now, env);
            }
        }
    }

    public void tick() {
        long now = env.gameTime();
        Iterator<NpcBrain> iterator = brains.values().iterator();
        List<NpcBrain> persist = new ArrayList<>();
        List<NpcBrain> due = new ArrayList<>();
        while (iterator.hasNext()) {
            NpcBrain brain = iterator.next();
            boolean tracked = now - brain.lastSeen() <= TRACK_TICKS;
            if (!tracked && !(brain.directive() != null && env.exists(brain.handle()))) {
                brain.markUntracked();
                if (brain.directive() == null && now - brain.lastSeen() > DROP_UNTRACKED_TICKS) {
                    persist(brain);
                    iterator.remove();
                }
                continue;
            }
            if (brain.isDue(now)) {
                due.add(brain);
            } else if (brain.consumeDirty()) {
                persist.add(brain);
            }
        }
        if (due.size() > IDLE_PATHS_PER_TICK) {
            due.sort(Comparator.comparingLong(NpcBrain::dueAt));
        }
        int paths = 0;
        for (NpcBrain brain : due) {
            boolean idle = brain.directive() == null;
            if (!idle || paths < IDLE_PATHS_PER_TICK) {
                think(brain, now);
                if (brain.takeMoved() && idle) {
                    paths++;
                }
            }
            if (brain.consumeDirty()) {
                persist.add(brain);
            }
        }
        persist.forEach(this::persist);
    }

    private void think(NpcBrain brain, long now) {
        try {
            brain.think(now, env);
        } catch (RuntimeException e) {
            env.debug("Talkbox behavior of " + brain.handle().npc() + " failed: " + e);
        }
    }

    public void removed(String entity) {
        NpcBrain brain = brains.remove(entity);
        if (brain == null) {
            return;
        }
        brain.endAlly(env);
        persist(brain);
        env.memory().markGone(entity);
    }

    public void forget(String entity) {
        NpcBrain brain = brains.remove(entity);
        if (brain != null) {
            brain.endAlly(env);
            brain.release(env.stage());
        }
        if (env.memory().remove(entity)) {
            env.memoryChanged();
        }
    }

    public Optional<BehaviorMemory.Entry> died(String entity) {
        NpcBrain brain = brains.remove(entity);
        if (brain != null) {
            brain.endAlly(env);
            brain.release(env.stage());
            persist(brain);
        }
        Optional<BehaviorMemory.Entry> entry = env.memory().entry(entity);
        entry.ifPresent(e -> {
            env.memory().put(entity, new BehaviorMemory.Entry(e.npc(), e.spawnHome(), e.customHome(), e.override(), null, e.lastSeen()));
            env.memoryChanged();
        });
        return entry;
    }

    public void reload() {
        long now = env.gameTime();
        Iterator<NpcBrain> iterator = brains.values().iterator();
        while (iterator.hasNext()) {
            NpcBrain brain = iterator.next();
            Optional<BehaviorPlan> plan = env.plan(brain.handle().npc());
            if (plan.isEmpty()) {
                brain.endAlly(env);
                brain.release(env.stage());
                iterator.remove();
            } else {
                brain.replan(plan.get(), now, env.stage());
            }
        }
    }

    public void clear() {
        for (NpcBrain brain : brains.values()) {
            brain.endAlly(env);
            persist(brain);
        }
        brains.clear();
    }

    public void talking(NpcHandle handle, boolean talking) {
        if (handle == null || handle.kind() != NpcHandle.Kind.ENTITY) {
            return;
        }
        NpcBrain brain = talking ? obtain(handle) : brains.get(handle.handle());
        if (brain != null) {
            brain.setTalking(talking, env.gameTime());
        }
    }

    public Optional<NpcStatus> status(String entity) {
        return brain(entity).map(NpcBrain::status);
    }

    public Optional<NpcStatus> statusOf(TbId npc) {
        for (NpcBrain brain : brains.values()) {
            if (brain.handle().npc().equals(npc)) {
                return Optional.of(brain.status());
            }
        }
        return Optional.empty();
    }

    public Optional<TbId> walkTo(NpcHandle handle, PlaceRef to, double speed, Then then, UUID player, boolean wait) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return Optional.empty();
        }
        Optional<Vec3> target = brain.resolve(to, player, env);
        if (target.isEmpty()) {
            env.debug("Talkbox behavior: " + handle.npc() + " cannot resolve walk_to place " + to);
            return Optional.empty();
        }
        TbId event = wait ? DirectiveSignal.arrivalEvent(handle) : null;
        brain.setDirective(new Directive.WalkTo(target.get(), speed, then, player, event, false), env.gameTime(), env.stage());
        persist(brain);
        return Optional.ofNullable(event);
    }

    public boolean follow(NpcHandle handle, UUID player, double distance, double speed, double teleportDistance, int durationTicks) {
        NpcBrain brain = obtain(handle);
        if (brain == null || player == null) {
            return false;
        }
        long now = env.gameTime();
        brain.setDirective(new Directive.Follow(player, distance, speed, teleportDistance, durationTicks > 0 ? now + durationTicks : 0), now,
                env.stage());
        persist(brain);
        return true;
    }

    public boolean ally(NpcHandle handle, UUID player, double distance, double speed, double teleportDistance, int durationTicks,
            boolean crossDimensions) {
        NpcBrain brain = obtain(handle);
        if (brain == null || player == null) {
            return false;
        }
        long now = env.gameTime();
        brain.setDirective(new Directive.Ally(player, distance, speed, teleportDistance, durationTicks > 0 ? now + durationTicks : 0, crossDimensions),
                now, env.stage());
        persist(brain);
        return true;
    }

    public boolean lead(NpcHandle handle, UUID player, LeadRequest request) {
        NpcBrain brain = obtain(handle);
        if (brain == null || player == null) {
            return false;
        }
        List<Vec3> points = new ArrayList<>();
        for (PlaceRef via : request.via()) {
            brain.resolve(via, player, env).ifPresent(points::add);
        }
        Optional<Vec3> destination = brain.resolve(request.to(), player, env);
        if (destination.isEmpty()) {
            env.debug("Talkbox behavior: " + handle.npc() + " cannot resolve lead destination " + request.to());
            return false;
        }
        points.add(destination.get());
        long now = env.gameTime();
        brain.setDirective(new Directive.Lead(player, points, request.speed(), request.waitDistance(), request.resumeDistance(),
                request.arriveDistance(), request.giveUpTicks() > 0 ? now + request.giveUpTicks() : 0, request.onArrive(), request.onGiveUp(),
                request.then()), now, env.stage());
        persist(brain);
        return true;
    }

    public boolean stop(NpcHandle handle, Then then) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return false;
        }
        brain.stop(then == null ? Then.RESUME : then, env.gameTime(), env);
        persist(brain);
        return true;
    }

    public boolean goHome(NpcHandle handle, UUID player) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return false;
        }
        Optional<Vec3> home = brain.resolve(PlaceRef.HOME, player, env);
        if (home.isEmpty()) {
            return false;
        }
        brain.setDirective(new Directive.WalkTo(home.get(), brain.plan().speed(), Then.STAY, player, null, true), env.gameTime(), env.stage());
        persist(brain);
        return true;
    }

    public boolean setHome(NpcHandle handle, PlaceRef to, UUID player) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return false;
        }
        Optional<Vec3> pos = brain.resolve(to == null ? PlaceRef.HERE : to, player, env);
        if (pos.isEmpty()) {
            return false;
        }
        brain.setCustomHome(ShipFrames.anchor(pos.get(), brain.dimension(env.stage()).orElse(null)));
        persist(brain);
        return true;
    }

    public int moveHomesAboard(Collection<NpcHandle> handles) {
        int moved = 0;
        for (NpcHandle handle : handles) {
            NpcBrain brain = obtain(handle);
            Optional<PlaceRef.Point> home = brain == null ? Optional.empty() : brain.home();
            if (home.isEmpty() || home.get().onShip()) {
                continue;
            }
            TbId dimension = home.get().dimension() != null ? home.get().dimension() : brain.dimension(env.stage()).orElse(null);
            PlaceRef.Point aboard = ShipFrames.anchor(home.get().pos(), dimension);
            if (aboard.onShip()) {
                brain.setCustomHome(aboard);
                persist(brain);
                moved++;
            }
        }
        return moved;
    }

    public boolean setIdle(NpcHandle handle, String idle, PlaceRef at, int durationTicks, UUID player) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return false;
        }
        long now = env.gameTime();
        if (idle == null || DEFAULT_IDLE.equals(idle)) {
            brain.setOverride(null, now);
            persist(brain);
            return true;
        }
        Optional<Vec3> pos = brain.resolve(at == null ? brain.plan().idleAt() : at, player, env);
        if (pos.isEmpty()) {
            return false;
        }
        BehaviorPlan plan = brain.plan();
        double radius = plan.idle() instanceof Activity.Wander wander ? wander.radius() : 0;
        ParseContext quiet = new ParseContext(handle.npc(), "set_idle", new ContentProblems());
        Activity activity = BehaviorParser.activity(BehaviorParser.idleName(idle, false, quiet), radius, plan.wanderSpeed(), plan.patrol(), null,
                quiet);
        brain.setOverride(new IdleOverride(activity, ShipFrames.anchor(pos.get(), brain.dimension(env.stage()).orElse(null)),
                durationTicks > 0 ? now + durationTicks : 0, false, null), now);
        persist(brain);
        return true;
    }

    public boolean pilot(NpcHandle handle, PlaceRef to, PilotOrder order, UUID player) {
        NpcBrain brain = obtain(handle);
        if (brain == null) {
            return false;
        }
        Optional<Vec3> pos = brain.resolve(to, player, env);
        return pos.isPresent() && env.stage().pilotNpc(handle, pos.get(), order, false);
    }

    private NpcBrain obtain(NpcHandle handle) {
        if (handle == null || handle.kind() != NpcHandle.Kind.ENTITY) {
            return null;
        }
        NpcBrain brain = brains.get(handle.handle());
        if (brain != null && brain.handle().npc().equals(handle.npc())) {
            return brain;
        }
        Optional<BehaviorPlan> plan = env.plan(handle.npc());
        if (plan.isEmpty()) {
            return null;
        }
        MotionStage stage = env.stage();
        MotionStage.NpcBody body = stage.bodyKind(handle);
        if (body == MotionStage.NpcBody.OTHER) {
            return null;
        }
        if (brain != null) {
            brain.release(stage);
        }
        brain = new NpcBrain(handle, plan.get(), body);
        long now = env.gameTime();
        brain.seen(now);
        Optional<BehaviorMemory.Entry> stored = env.memory().entry(handle.handle()).filter(entry -> entry.npc().equals(handle.npc()));
        if (stored.isPresent()) {
            restore(brain, stored.get());
            brain.markUntracked();
        } else {
            NpcBrain created = brain;
            stage.npcPosition(handle).ifPresent(pos -> created.captureHome(pos, stage.npcDimension(handle).orElse(null)));
        }
        brains.put(handle.handle(), brain);
        persist(brain);
        return brain;
    }

    private void restore(NpcBrain brain, BehaviorMemory.Entry entry) {
        brain.restoreHomes(entry.spawnHome(), entry.customHome());
        BehaviorCodec.decodeOverride(entry.override(), brain.plan()).ifPresent(brain::restoreOverride);
        BehaviorCodec.decodeDirective(entry.directive(), LogicReader.REGISTRIES, env::debug).ifPresent(directive ->
                brain.restoreDirective(directive, BehaviorCodec.decodeWaypoint(entry.directive())));
        if (brain.spawnHome() == null) {
            MotionStage stage = env.stage();
            stage.npcPosition(brain.handle()).ifPresent(pos -> brain.captureHome(pos, stage.npcDimension(brain.handle()).orElse(null)));
        }
    }

    private void persist(NpcBrain brain) {
        brain.consumeDirty();
        BehaviorMemory.Entry entry = new BehaviorMemory.Entry(brain.handle().npc(), brain.spawnHome(), brain.customHome(),
                brain.override() == null ? null : BehaviorCodec.encodeOverride(brain.override()),
                brain.directive() == null ? null : BehaviorCodec.encodeDirective(brain.directive(), brain.waypoint()), brain.lastSeen());
        env.memory().put(brain.handle().handle(), entry);
        env.memoryChanged();
    }

    public List<String> describe(NpcHandle handle) {
        NpcBrain brain = handle == null ? null : brains.get(handle.handle());
        if (brain == null) {
            return List.of("No behavior is running for " + (handle == null ? "that entity" : handle.npc()));
        }
        NpcStatus status = brain.status();
        List<String> lines = new ArrayList<>();
        lines.add("Behavior of " + handle.npc() + " (" + brain.body() + "): " + status.activity()
                + (status.block() == null ? "" : " [schedule " + status.block() + "]"));
        brain.home().ifPresent(home -> lines.add("  home " + home + (brain.customHome() != null ? " (set)" : "")));
        if (brain.directive() != null) {
            lines.add("  directive " + brain.directive().getClass().getSimpleName()
                    + (brain.directive().player() == null ? "" : " for " + brain.directive().player()));
        }
        if (brain.override() != null) {
            lines.add("  override " + brain.override().activity().name() + " at " + brain.override().at());
        }
        if (brain.isTalking()) {
            lines.add("  paused while talking");
        }
        return lines;
    }
}
