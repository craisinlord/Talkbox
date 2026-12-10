package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.DayTime;
import com.craisinlord.talkbox.core.behavior.DirectiveHook;
import com.craisinlord.talkbox.core.behavior.LeadRequest;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.behavior.server.BehaviorEnvironment;
import com.craisinlord.talkbox.core.behavior.server.BehaviorMemory;
import com.craisinlord.talkbox.core.behavior.server.BehaviorService;
import com.craisinlord.talkbox.core.behavior.server.Directive;
import com.craisinlord.talkbox.core.behavior.server.DirectiveSignal;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.behavior.server.NpcBrain;
import com.craisinlord.talkbox.core.behavior.server.NpcDirector;
import com.craisinlord.talkbox.core.behavior.server.NpcStatus;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.ship.PilotOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.random.RandomGenerator;

final class BehaviorBridge implements BehaviorEnvironment, ServerService {
    static final String FEATURE = "npcBehaviors";
    static final List<String> ACTIONS = List.of("status", "stop", "home", "sethome");
    private static final long SEED_SALT = 0x2545F4914F6CDD1DL;

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final BehaviorService service;
    private final SplittableRandom random;
    private final BehaviorMemory detached = new BehaviorMemory();
    private MotionStage stage;

    BehaviorBridge(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
        this.random = new SplittableRandom(server.options().clockMillis().getAsLong() ^ SEED_SALT);
        this.service = new BehaviorService(this);
    }

    @Override
    public String serviceName() {
        return "behaviors";
    }

    @Override
    public void contentReloaded(ContentSet content) {
        service.reload();
    }

    @Override
    public void npcChanged(NpcChange change) {
        switch (change.kind()) {
            case REMOVED:
                service.removed(change.handle());
                break;
            case DIED:
                if (!change.returns()) {
                    service.forget(change.handle());
                }
                break;
            default:
                service.forget(change.handle());
                break;
        }
    }

    BehaviorService service() {
        return service;
    }

    boolean enabled() {
        return server.config().features().isEnabled(FEATURE);
    }

    void tick() {
        if (enabled()) {
            service.tick();
        }
    }

    void seen(List<NpcHandle> handles) {
        if (enabled()) {
            service.seen(handles);
        }
    }

    void forget(String entity) {
        service.forget(entity);
    }

    Optional<BehaviorMemory.Entry> died(String entity) {
        return service.died(entity);
    }

    @Override
    public void stop() {
        service.clear();
    }

    void talking(NpcHandle handle, NpcDefinition npc, boolean talking) {
        if (!enabled() || handle == null) {
            return;
        }
        if (talking && npc != null && !npc.behavior().freezeAiWhileTalking()) {
            return;
        }
        service.talking(handle, talking);
    }

    NpcDirector director(NpcHandle handle, UUID player) {
        return enabled() ? new Director(handle, player) : NpcDirector.NONE;
    }

    Optional<NpcStatus> status(NpcHandle handle, UUID player, TbId npc) {
        if (npc == null || handle != null && handle.npc().equals(npc) && handle.kind() == NpcHandle.Kind.ENTITY) {
            return handle == null ? Optional.empty() : service.status(handle.handle());
        }
        NpcHandle near = player == null ? null : nearest(player, npc);
        if (near != null) {
            Optional<NpcStatus> found = service.status(near.handle());
            if (found.isPresent()) {
                return found;
            }
        }
        return service.statusOf(npc);
    }

    List<String> command(NpcHandle handle, String action, UUID actor) {
        if (handle == null || handle.kind() != NpcHandle.Kind.ENTITY) {
            return List.of("That entity is not a Talkbox NPC");
        }
        if (!enabled()) {
            return List.of("NPC behaviors are turned off (feature toggle " + FEATURE + ")");
        }
        switch (action == null ? "status" : action) {
            case "stop":
                return List.of(service.stop(handle, Then.STAY) ? "Stopped " + handle.npc() : "No behavior for " + handle.npc());
            case "home":
                return List.of(service.goHome(handle, actor) ? handle.npc() + " is walking home" : handle.npc() + " has no reachable home");
            case "sethome":
                return List.of(service.setHome(handle, PlaceRef.HERE, actor) ? "Home of " + handle.npc() + " set to its position"
                        : "Could not set the home of " + handle.npc());
            case "status":
                return service.describe(handle);
            default:
                return List.of("Unknown behavior action '" + action + "'; expected " + String.join(", ", ACTIONS));
        }
    }

    @Override
    public MotionStage stage() {
        if (stage == null) {
            stage = server.platform().motionStage();
        }
        return stage;
    }

    @Override
    public long gameTime() {
        return server.platform().gameTime();
    }

    @Override
    public Optional<BehaviorPlan> plan(TbId npc) {
        return server.content().content().npc(npc).map(NpcDefinition::plan);
    }

    @Override
    public boolean exists(NpcHandle npc) {
        return server.platform().resolveNpc(npc.handle()).isPresent();
    }

    @Override
    public NpcClock clock(NpcHandle npc) {
        ActionContext ctx = server.npcContext(npc, new SplittableRandom(random.nextLong()));
        return new NpcClock(DayTime.timeOfDay(ctx.world().dayTime()), ctx.world().day(), condition -> condition.test(ctx));
    }

    @Override
    public boolean playerNear(NpcHandle npc, Vec3 at, double range) {
        MotionStage motion = stage();
        Optional<TbId> dimension = motion.npcDimension(npc);
        for (UUID player : server.platform().onlinePlayers()) {
            if (server.online(player).isEmpty()) {
                continue;
            }
            Optional<TbId> theirs = motion.playerDimension(player);
            if (dimension.isPresent() && theirs.isPresent() && !dimension.get().equals(theirs.get())) {
                continue;
            }
            if (motion.playerPosition(player).distanceTo(at) <= range) {
                return true;
            }
        }
        return false;
    }

    boolean walkingFor(UUID player, NpcHandle npc) {
        return service.brain(npc.handle()).map(NpcBrain::directive)
                .filter(directive -> directive instanceof Directive.WalkTo walk && walk.awaitEvent() != null && player.equals(walk.player()))
                .isPresent();
    }

    @Override
    public boolean isOnline(UUID player) {
        return server.online(player).isPresent();
    }

    @Override
    public void emote(NpcHandle npc, String emote, int ticks) {
        server.showEmote(npc, emote, ticks);
    }

    @Override
    public void signal(DirectiveSignal signal) {
        server.react("NPC behavior signal", () -> handle(signal));
    }

    private void handle(DirectiveSignal signal) {
        UUID player = signal.player();
        if (signal.kind() == DirectiveSignal.Kind.ARRIVED && player != null) {
            if (signal.awaitEvent() != null) {
                sessions.manager().notifyEvent(player, signal.awaitEvent());
            }
        }
        if (player == null) {
            return;
        }
        if (signal.kind().barkEvent() != null) {
            server.postBarkEvent(player, signal.npc(), signal.kind().barkEvent());
        }
        if (signal.hook() != null && !signal.hook().isEmpty()) {
            runHook(signal.npc(), player, signal.hook());
        }
    }

    private void runHook(NpcHandle npc, UUID player, DirectiveHook hook) {
        StartQueue queue = server.startQueue();
        String source = "lead:" + npc.handle();
        if (!hook.actions().isEmpty()) {
            queue.submit(new StartQueue.StartJob(player, source, 0, StartQueue.BusyPolicy.QUEUE, 0, null,
                    new StartQueue.Launch.Actions(hook.actions(), npc), null));
        }
        StartQueue.Launch launch = null;
        if (hook.start() instanceof Target.Dialogue dialogue) {
            launch = new StartQueue.Launch.Dialogue(dialogue.dialogue(), dialogue.node(), new StartQueue.NpcRef.Handle(npc), null, TriggerKind.API);
        } else if (hook.start() instanceof Target.Sequence sequence) {
            launch = new StartQueue.Launch.Sequence(sequence.sequence());
        }
        if (launch != null) {
            queue.submit(new StartQueue.StartJob(player, source, 0, StartQueue.BusyPolicy.QUEUE, gameTime() + StartQueue.DEFAULT_EXPIRE_TICKS, null,
                    launch, null));
        }
    }

    @Override
    public void allyEngaged(NpcHandle npc, UUID player, double distance) {
        server.battles().allyEngaged(npc, player, distance);
    }

    @Override
    public void allyEnded(NpcHandle npc) {
        server.battles().allyEnded(npc);
    }

    @Override
    public boolean isFighting(NpcHandle npc) {
        return server.battles().isFighting(npc);
    }

    @Override
    public boolean travel(NpcHandle npc, TbId dimension, Vec3 pos) {
        return server.battles().travel(npc, dimension, pos);
    }

    @Override
    public BehaviorMemory memory() {
        return server.isStarted() ? server.storage().world().sections().get(BehaviorMemory.SECTION) : detached;
    }

    @Override
    public void memoryChanged() {
        if (server.isStarted()) {
            server.storage().world().markDirty();
        }
    }

    @Override
    public RandomGenerator random() {
        return random;
    }

    @Override
    public void debug(String message) {
        server.platform().log().debug(message);
    }

    private NpcHandle nearest(UUID player, TbId npc) {
        Optional<OnlinePlayer> online = server.online(player);
        if (online.isEmpty()) {
            return null;
        }
        NpcHandle best = null;
        double bestDistance = Double.MAX_VALUE;
        for (NpcHandle handle : new ArrayList<>(online.get().nearby().values())) {
            if (handle.kind() != NpcHandle.Kind.ENTITY || !handle.npc().equals(npc)) {
                continue;
            }
            double distance = server.platform().distanceTo(player, handle);
            if (best == null || distance < bestDistance) {
                best = handle;
                bestDistance = distance;
            }
        }
        return best;
    }

    private final class Director implements NpcDirector {
        private final NpcHandle handle;
        private final UUID player;

        private Director(NpcHandle handle, UUID player) {
            this.handle = handle;
            this.player = player;
        }

        private NpcHandle target(TbId npc) {
            if (npc == null || handle != null && handle.npc().equals(npc) && handle.kind() == NpcHandle.Kind.ENTITY) {
                return handle != null && handle.kind() == NpcHandle.Kind.ENTITY ? handle : null;
            }
            NpcHandle near = player == null ? null : nearest(player, npc);
            return near != null && server.isNpcVisible(player, near) ? near : null;
        }

        @Override
        public Optional<TbId> walkTo(TbId npc, PlaceRef to, double speed, Then then, boolean wait) {
            NpcHandle target = target(npc);
            if (target == null) {
                return Optional.empty();
            }
            return service.walkTo(target, to, speed, then, player, wait);
        }

        @Override
        public boolean follow(TbId npc, double distance, double speed, double teleportDistance, int durationTicks) {
            NpcHandle target = target(npc);
            return target != null && service.follow(target, player, distance, speed, teleportDistance, durationTicks);
        }

        @Override
        public boolean ally(TbId npc, double distance, double speed, double teleportDistance, int durationTicks, boolean crossDimensions) {
            NpcHandle target = target(npc);
            return target != null && service.ally(target, player, distance, speed, teleportDistance, durationTicks, crossDimensions);
        }

        @Override
        public boolean lead(TbId npc, LeadRequest request) {
            NpcHandle target = target(npc);
            return target != null && service.lead(target, player, request);
        }

        @Override
        public boolean stop(TbId npc, Then then) {
            NpcHandle target = target(npc);
            return target != null && service.stop(target, then);
        }

        @Override
        public boolean goHome(TbId npc) {
            NpcHandle target = target(npc);
            return target != null && service.goHome(target, player);
        }

        @Override
        public boolean setHome(TbId npc, PlaceRef to) {
            NpcHandle target = target(npc);
            return target != null && service.setHome(target, to, player);
        }

        @Override
        public boolean setIdle(TbId npc, String idle, PlaceRef at, int durationTicks) {
            NpcHandle target = target(npc);
            return target != null && service.setIdle(target, idle, at, durationTicks, player);
        }

        @Override
        public boolean pilot(TbId npc, PlaceRef to, PilotOrder order, boolean playerShip) {
            NpcHandle target = target(npc);
            if (target == null) {
                return false;
            }
            PilotOrder flown = order;
            if (playerShip) {
                Optional<String> ship = ShipFrames.carrying(player);
                if (ship.isEmpty()) {
                    return false;
                }
                flown = order.onShip(ship.get());
            }
            return service.pilot(target, to, flown, player);
        }
    }
}
