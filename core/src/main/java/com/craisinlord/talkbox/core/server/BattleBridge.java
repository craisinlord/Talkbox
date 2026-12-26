package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.battle.load.BattleCategoryLoader;
import com.craisinlord.talkbox.core.battle.server.BattleEnvironment;
import com.craisinlord.talkbox.core.battle.server.BattleMemory;
import com.craisinlord.talkbox.core.battle.server.BattleRun;
import com.craisinlord.talkbox.core.battle.server.BattleService;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.behavior.server.NpcBrain;
import com.craisinlord.talkbox.core.behavior.server.MotionStage;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class BattleBridge implements BattleEnvironment, ServerService {
    private static final long SEED_SALT = 0x6A09E667F3BCC909L;
    static final String COMMAND_START = "start";
    static final String COMMAND_STOP = "stop";
    static final String COMMAND_LIST = "list";

    private static final class AllyLink {
        private final NpcHandle handle;
        private final UUID player;
        private final double distance;
        private TbId battle;

        private AllyLink(NpcHandle handle, UUID player, double distance) {
            this.handle = handle;
            this.player = player;
            this.distance = distance;
        }

        NpcHandle handle() {
            return handle;
        }

        UUID player() {
            return player;
        }

        double distance() {
            return distance;
        }
    }

    private final TalkboxServer server;
    private final BattleService service;
    private final SplittableRandom random;
    private final BattleMemory detached = new BattleMemory();
    private final Map<String, AllyLink> allies = new LinkedHashMap<>();
    private final Map<String, NpcHandle> hostiles = new LinkedHashMap<>();
    private final Set<String> away = new HashSet<>();

    BattleBridge(TalkboxServer server) {
        this.server = server;
        this.random = new SplittableRandom(server.options().clockMillis().getAsLong() ^ SEED_SALT);
        this.service = new BattleService(this);
    }

    @Override
    public String serviceName() {
        return "battles";
    }

    public BattleService service() {
        return service;
    }

    @Override
    public void contentReloaded(ContentSet content) {
        for (NpcHandle handle : new ArrayList<>(hostiles.values())) {
            hostiles.remove(handle.handle());
            combat().disengage(handle);
        }
        for (AllyLink link : new ArrayList<>(allies.values())) {
            engageAlly(link);
        }
    }

    @Override
    public void stop() {
        service.unload();
        allies.clear();
        hostiles.clear();
        away.clear();
    }

    @Override
    public void npcChanged(NpcChange change) {
        if (change.kind() == NpcChange.Kind.DIED || change.kind() == NpcChange.Kind.UNBOUND) {
            allies.remove(change.handle());
            hostiles.remove(change.handle());
        }
    }

    void tick() {
        if (server.isStarted()) {
            service.tick();
        }
    }

    List<NpcHandle> seen(List<NpcHandle> handles) {
        if (handles.isEmpty()) {
            return handles;
        }
        CombatStage combat = combat();
        List<NpcHandle> kept = new ArrayList<>(handles.size());
        for (NpcHandle handle : handles) {
            if (handle.kind() != NpcHandle.Kind.ENTITY) {
                kept.add(handle);
                continue;
            }
            if (service.isStandIn(handle.handle()) || server.sequences().actors().isActor(handle.handle())) {
                continue;
            }
            boolean shouldHide = hidden(handle.npc());
            if (shouldHide && away.add(handle.handle())) {
                combat.setAway(handle, true);
            } else if (!shouldHide && (away.remove(handle.handle()) || combat.isAway(handle))) {
                combat.setAway(handle, false);
            }
            if (shouldHide) {
                continue;
            }
            kept.add(handle);
            AllyLink link = allies.get(handle.handle());
            if (link == null) {
                checkHostile(handle);
            } else if (!combat.isEngaged(handle)) {
                engageAlly(link);
            }
        }
        return kept;
    }

    private void checkHostile(NpcHandle handle) {
        boolean hostile = service.side(handle.npc()) == CombatSide.HOSTILE;
        boolean engaged = hostiles.containsKey(handle.handle());
        if (hostile && (!engaged || !combat().isEngaged(handle))) {
            CombatSpec spec = server.content().content().npc(handle.npc()).map(NpcDefinition::combat).orElse(null);
            hostiles.put(handle.handle(), handle);
            combat().engage(handle, CombatOrders.standing((spec == null ? CombatSpec.of(CombatRole.MELEE) : spec).withSide(CombatSide.HOSTILE)));
        } else if (!hostile && engaged) {
            hostiles.remove(handle.handle());
            combat().disengage(handle);
        }
    }

    @Override
    public void sideChanged(TbId npc) {
        boolean hostile = service.side(npc) == CombatSide.HOSTILE;
        for (NpcHandle handle : new ArrayList<>(hostiles.values())) {
            if (handle.npc().equals(npc) && !hostile) {
                hostiles.remove(handle.handle());
                combat().disengage(handle);
            }
        }
        if (hostile) {
            for (AllyLink link : new ArrayList<>(allies.values())) {
                if (link.handle().npc().equals(npc)) {
                    server.behaviors().service().stop(link.handle(), Then.RESUME);
                    allyEnded(link.handle());
                }
            }
        }
    }

    boolean isCopy(String entity) {
        return service.isStandIn(entity) || service.isSpawned(entity) || server.sequences().actors().isActor(entity);
    }

    void escaped(NpcHandle handle, UUID player) {
        TbId npc = handle.npc();
        CombatSpec spec = server.content().content().npc(npc).map(NpcDefinition::combat).orElse(null);
        CombatSpec.Escape escape = spec == null || spec.downed() == null ? null : spec.downed().escape();
        String entity = handle.handle();
        boolean copy = isCopy(entity);
        service.escaped(npc, entity, player, copy ? null : escape);
        if (copy) {
            combat().remove(entity, BattleService.EFFECT_NONE);
            return;
        }
        if (allies.containsKey(entity)) {
            server.behaviors().service().stop(handle, Then.STAY);
            allyEnded(handle);
        }
        if (hostiles.remove(entity) != null) {
            combat().disengage(handle);
        }
        server.behaviors().service().brain(entity).flatMap(NpcBrain::home).ifPresent(home -> {
            Optional<TbId> dimension = motion().npcDimension(handle);
            if (home.dimension() == null || dimension.isEmpty() || home.dimension().equals(dimension.get())) {
                motion().teleportNpc(handle, home.pos());
            } else {
                combat().travel(handle, home.dimension(), home.pos());
            }
        });
        if (escape != null && escape.hides() && away.add(entity)) {
            combat().setAway(handle, true);
        }
    }

    boolean blocksInteraction(NpcHandle handle) {
        return handle != null && handle.kind() == NpcHandle.Kind.ENTITY && !service.isStandIn(handle.handle())
                && !server.sequences().actors().isActor(handle.handle()) && hidden(handle.npc());
    }

    private boolean hidden(TbId npc) {
        return service.isAway(npc) || server.sequences().actors().isAway(npc) || service.hiddenAfterEscape(npc);
    }

    boolean revive(UUID player, NpcHandle handle) {
        if (handle == null || handle.kind() != NpcHandle.Kind.ENTITY) {
            return false;
        }
        if (service.revive(handle.handle())) {
            return true;
        }
        AllyLink link = allies.get(handle.handle());
        if (link != null && combat().revive(handle.handle())) {
            server.postBarkEvent(player, handle, BattleService.ALLY_REVIVED);
            return true;
        }
        return false;
    }

    void allyEngaged(NpcHandle handle, UUID player, double distance) {
        AllyLink link = new AllyLink(handle, player, distance);
        allies.put(handle.handle(), link);
        hostiles.remove(handle.handle());
        engageAlly(link);
    }

    private void engageAlly(AllyLink link) {
        Optional<NpcDefinition> npc = server.content().content().npc(link.handle().npc());
        CombatSpec spec = npc.map(NpcDefinition::combat).orElse(null);
        if (spec == null) {
            return;
        }
        CombatOrders orders = CombatOrders.ally(spec.withSide(CombatSide.PLAYER), link.player(), link.distance());
        Optional<BattleRun> run = service.activeFor(link.player());
        if (run.isPresent()) {
            Optional<BattleDefinition> battle = battle(run.get().battle());
            if (battle.isPresent()) {
                orders = orders.inBattle(run.get().battle(), battle.get().enemies(), battle.get().boss());
                link.battle = run.get().battle();
            }
        }
        combat().engage(link.handle(), orders);
    }

    void allyEnded(NpcHandle handle) {
        if (allies.remove(handle.handle()) != null) {
            combat().disengage(handle);
        }
    }

    boolean isFighting(NpcHandle handle) {
        return combat().isFighting(handle);
    }

    boolean travel(NpcHandle handle, TbId dimension, Vec3 pos) {
        return combat().travel(handle, dimension, pos);
    }

    BattleAccess access(UUID player) {
        return service.access(player);
    }

    @Override
    public void ordersChanged(UUID player) {
        boolean inBattle = service.activeFor(player).isPresent();
        for (AllyLink link : new ArrayList<>(allies.values())) {
            if (!link.player().equals(player)) {
                continue;
            }
            if (link.battle != null && !inBattle) {
                server.behaviors().service().stop(link.handle(), Then.RESUME);
            } else {
                engageAlly(link);
            }
        }
    }

    @Override
    public boolean alreadyAlly(UUID player, TbId npc) {
        for (AllyLink link : allies.values()) {
            if (link.player().equals(player) && link.handle().npc().equals(npc)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public long gameTime() {
        return server.platform().gameTime();
    }

    @Override
    public CombatStage combat() {
        return server.platform().combatStage();
    }

    @Override
    public MotionStage motion() {
        return server.platform().motionStage();
    }

    @Override
    public boolean isOnline(UUID player) {
        return server.online(player).isPresent();
    }

    @Override
    public Optional<BattleDefinition> battle(TbId id) {
        return Optional.ofNullable(BattleCategoryLoader.all(server.content().content()).get(id));
    }

    @Override
    public Optional<NpcDefinition> npc(TbId id) {
        return server.content().content().npc(id);
    }

    @Override
    public EvalContext context(UUID player) {
        return server.online(player).<EvalContext>map(server::questContext)
                .orElseGet(() -> server.npcContext(null, new SplittableRandom(random.nextLong())));
    }

    @Override
    public void launch(UUID player, Target target) {
        StartQueue.Launch launch = null;
        if (target instanceof Target.Dialogue dialogue) {
            launch = new StartQueue.Launch.Dialogue(dialogue.dialogue(), dialogue.node(), null, null, null, TriggerKind.API);
        } else if (target instanceof Target.Sequence sequence) {
            launch = new StartQueue.Launch.Sequence(sequence.sequence());
        }
        if (launch != null) {
            server.startQueue().submit(new StartQueue.StartJob(player, "battle", 0, StartQueue.BusyPolicy.QUEUE,
                    gameTime() + StartQueue.DEFAULT_EXPIRE_TICKS, null, launch, null));
        }
    }

    @Override
    public void post(UUID player, TbId event) {
        server.react("battle event", () -> server.postEvent(player, event));
    }

    @Override
    public void bark(UUID player, String entity, TbId npc, TbId event) {
        Optional<NpcHandle> handle = server.platform().resolveNpc(entity);
        NpcHandle target = handle.orElse(NpcHandle.entity(npc, entity, -1));
        server.react("battle bark", () -> server.postBarkEvent(player, target, event));
    }

    @Override
    public BattleMemory memory() {
        return server.isStarted() ? server.storage().world().sections().get(BattleMemory.SECTION) : detached;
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

    List<String> command(String action, UUID player, TbId battle) {
        service.load();
        switch (action == null ? "" : action) {
            case COMMAND_START:
                return startCommand(player, battle);
            case COMMAND_STOP:
                return stopCommand(player, battle);
            case COMMAND_LIST:
                return listCommand();
            default:
                return List.of("Unknown battle action '" + action + "'; expected start, stop or list");
        }
    }

    private List<String> startCommand(UUID player, TbId battle) {
        if (player == null) {
            return List.of("Name a player to start " + battle + " for");
        }
        String name = server.playerName(player);
        if (battle == null || battle(battle).isEmpty()) {
            return List.of("Unknown battle " + battle);
        }
        if (!combat().supported()) {
            return List.of("Battles do not run on this Minecraft version");
        }
        Optional<BattleRun> running = service.activeFor(player);
        if (running.isPresent()) {
            return List.of(name + " is already in " + running.get().battle() + "; stop it first");
        }
        return List.of(service.start(player, battle) ? "Started " + battle + " for " + name : "Could not start " + battle + " for " + name);
    }

    private List<String> stopCommand(UUID player, TbId battle) {
        int stopped = 0;
        for (BattleRun run : service.runs()) {
            if ((player == null || run.player().equals(player)) && (battle == null || run.battle().equals(battle))
                    && service.end(run.player(), run.battle(), BattleAccess.Outcome.LOST)) {
                stopped++;
            }
        }
        String what = battle == null ? "battle" : battle.toString();
        String who = player == null ? "" : " for " + server.playerName(player);
        if (stopped == 0) {
            return List.of("No " + what + " is running" + who);
        }
        return List.of("Stopped " + stopped + " " + (battle == null ? (stopped == 1 ? "battle" : "battles") : what) + who + " (counted as lost)");
    }

    private List<String> listCommand() {
        List<BattleRun> runs = service.runs();
        if (runs.isEmpty()) {
            return List.of("No battle is running");
        }
        List<String> lines = new ArrayList<>();
        for (BattleRun run : runs) {
            lines.add(run.battle() + " for " + server.playerName(run.player()) + ": " + run.spawned().size() + " on the field, "
                    + run.pending().size() + " to come" + (run.anchored() ? " at " + where(run.anchor()) + (run.dimension() == null ? ""
                    : " in " + run.dimension()) : ", waiting for the player"));
        }
        return lines;
    }

    private static String where(Vec3 at) {
        return Math.round(at.x()) + " " + Math.round(at.y()) + " " + Math.round(at.z());
    }

    Collection<String> allyEntities() {
        return List.copyOf(allies.keySet());
    }
}
