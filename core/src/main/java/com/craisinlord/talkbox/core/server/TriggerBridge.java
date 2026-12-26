package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.battle.load.BattleCategoryLoader;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.craisinlord.talkbox.core.trigger.load.TriggerCategoryLoader;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.core.trigger.server.TriggerEnvironment;
import com.craisinlord.talkbox.core.trigger.server.TriggerLaunch;
import com.craisinlord.talkbox.core.trigger.server.TriggerMemory;
import com.craisinlord.talkbox.core.trigger.server.TriggerIndex;
import com.craisinlord.talkbox.core.trigger.server.TriggerService;
import com.craisinlord.talkbox.core.world.PieceFrame;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

final class TriggerBridge implements TriggerEnvironment, ServerService {
    static final String FEATURE = "triggers";
    static final List<String> ACTIONS = List.of("list", "reset", "fire");
    private static final long SEED_SALT = 0x632BE59BD9B4E019L;

    private final TalkboxServer server;
    private final TriggerService service;
    private final SplittableRandom random;
    private final TriggerMemory detachedWorld = new TriggerMemory();

    TriggerBridge(TalkboxServer server) {
        this.server = server;
        this.random = new SplittableRandom(server.options().clockMillis().getAsLong() ^ SEED_SALT);
        this.service = new TriggerService(this);
    }

    @Override
    public String serviceName() {
        return "triggers";
    }

    TriggerService service() {
        return service;
    }

    boolean enabled() {
        return server.config().features().isEnabled(FEATURE);
    }

    @Override
    public void contentReloaded(ContentSet content) {
        List<TriggerSet> sets = new ArrayList<>(TriggerCategoryLoader.all(content).values());
        for (BattleDefinition battle : BattleCategoryLoader.all(content).values()) {
            if (battle.start() != null) {
                sets.add(battle.start());
            }
        }
        service.reload(sets);
        for (String line : unknownStructures()) {
            server.platform().log().warn("Talkbox: " + line);
        }
    }

    List<String> where(UUID player) {
        List<PieceFrame> pieces;
        Vec3 at;
        try {
            pieces = server.platform().piecesAt(player);
            at = pieces.isEmpty() ? null : server.platform().sequenceStage().playerPosition(player);
        } catch (RuntimeException e) {
            return List.of("  structure pieces could not be read: " + e.getMessage());
        }
        if (pieces.isEmpty()) {
            return service.index().hasPieceRegions() ? List.of("  not inside a structure piece") : List.of();
        }
        List<PieceFrame> tracked = service.regions().pieces(player);
        List<String> lines = new ArrayList<>();
        for (PieceFrame piece : pieces) {
            Vec3 local = piece.toLocal(at.x(), at.y(), at.z());
            lines.add("  in " + piece.describe() + ", local offset [" + round(local.x()) + ", " + round(local.y()) + ", " + round(local.z()) + "]"
                    + (tracked.contains(piece) ? ", watched by triggers" : ""));
        }
        return lines;
    }

    private static String round(double value) {
        return String.valueOf(Math.round(value * 10.0) / 10.0);
    }

    List<String> unknownStructures() {
        List<String> lines = new ArrayList<>();
        Map<String, Boolean> known = new HashMap<>();
        for (TriggerIndex.Entry entry : service.index().pieceRegions()) {
            String structure = ((TriggerEvent.Region) entry.trigger().event()).piece().structure().toString();
            boolean exists;
            try {
                exists = known.computeIfAbsent(structure, key -> server.platform().structureExists(key));
            } catch (RuntimeException e) {
                exists = true;
            }
            if (!exists) {
                lines.add("WARNING [" + entry.ref() + "] Unknown structure '" + structure + "'; the region never fires");
            }
        }
        return lines;
    }

    void tick() {
        if (enabled()) {
            service.tick();
        }
    }

    @Override
    public void stop() {
        service.clear();
    }

    @Override
    public void playerLeft(UUID player) {
        service.playerLeft(player);
    }

    Runnable withCauses(Runnable reaction) {
        return service.withCauses(reaction);
    }

    @Override
    public void turn(Runnable body) {
        server.reactions().looseTurn(body);
    }

    @Override
    public long turnId() {
        return server.reactions().turn();
    }

    void onQuestEvent(UUID player, QuestEvent event) {
        if (enabled() && (event instanceof QuestEvent.Move || event instanceof QuestEvent.Kill || event instanceof QuestEvent.AdvancementEarned)) {
            guard("quest event", () -> service.onQuestEvent(player, event));
        }
    }

    void onQuestChange(UUID player, QuestChange change) {
        if (!enabled()) {
            return;
        }
        if (change instanceof QuestChange.Abandoned) {
            guard("quest change", () -> service.onQuestChange(player, change.quest(), QuestState.NOT_STARTED, null,
                    Occurrence.QuestChanged.ABANDONED, 0));
            return;
        }
        String reason = change instanceof QuestChange.Failed failed ? failed.reason().key() : null;
        int times = change instanceof QuestChange.TurnedIn turnedIn ? turnedIn.timesCompleted() : 0;
        BarkTrigger.QuestChanged.of(player, change, Set.of())
                .ifPresent(q -> guard("quest change", () -> service.onQuestChange(player, q.quest(), q.state(), q.stage(), reason, times)));
    }

    void onJoin(UUID player, boolean freshState) {
        if (enabled()) {
            guard("join", () -> service.onJoin(player, freshState));
        }
    }

    void onDied(UUID player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {
        if (enabled()) {
            guard("death", () -> service.onDied(player, damageType, damageTags, killerType, killerTags));
        }
    }

    void onRespawned(UUID player) {
        if (enabled()) {
            guard("respawn", () -> service.onRespawned(player));
        }
    }

    void onSleep(UUID player, boolean started, boolean morning) {
        if (enabled()) {
            guard("sleep", () -> service.onSleep(player, started, morning));
        }
    }

    void onVariableChanged(UUID player, VariableRef ref, Value old, Value now, Collection<UUID> sharing) {
        if (enabled()) {
            guard("flag", () -> service.onVariableChanged(player, ref, old, now, sharing));
        }
    }

    void post(UUID player, Occurrence occurrence) {
        if (enabled() && player != null && occurrence != null) {
            guard(occurrence.type().id(), () -> service.dispatch(player, occurrence));
        }
    }

    boolean postCustom(UUID player, TbId event) {
        if (!enabled()) {
            return false;
        }
        try {
            return service.postCustom(player, event);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox custom trigger " + event + " failed for " + player, e);
            return false;
        }
    }

    boolean postAddon(UUID player, TbId kind, Object payload) {
        if (!enabled()) {
            return false;
        }
        try {
            return service.postAddon(player, kind, payload);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox trigger event " + kind + " failed for " + player, e);
            return false;
        }
    }

    ItemUseResult onItemUse(UUID player, ItemUse use) {
        if (!enabled()) {
            return ItemUseResult.PASS;
        }
        try {
            return service.onItemUse(player, use);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox item trigger for " + use.item() + " failed for " + player, e);
            return ItemUseResult.PASS;
        }
    }

    boolean fire(UUID player, TbId set, String id, boolean force) {
        if (!enabled() || player == null || set == null || id == null) {
            return false;
        }
        TriggerService.FireResult result = service.fire(player, set + TriggerSet.REF_SEPARATOR + id, force);
        return result.outcome() == TriggerLaunch.Outcome.LAUNCHED || result.outcome() == TriggerLaunch.Outcome.QUEUED;
    }

    List<String> command(String action, UUID player, TbId set, String id, boolean force) {
        if (!enabled()) {
            return List.of("Triggers are turned off (feature toggle " + FEATURE + ")");
        }
        String name = player == null ? "nobody" : server.playerName(player);
        switch (action == null ? "list" : action) {
            case "list":
                return service.describe(player);
            case "reset": {
                if (player == null || server.online(player).isEmpty()) {
                    return List.of("No loaded Talkbox state for " + name);
                }
                String target = set == null ? null : id == null ? set.toString() : set + TriggerSet.REF_SEPARATOR + id;
                int removed = service.reset(player, target);
                return List.of("Reset " + removed + " trigger memory " + (removed == 1 ? "entry" : "entries") + " for " + name
                        + (target == null ? "" : " (" + target + ")"));
            }
            case "fire": {
                if (set == null || id == null) {
                    return List.of("Name a trigger set and id to fire");
                }
                String ref = set + TriggerSet.REF_SEPARATOR + id;
                TriggerService.FireResult result = service.fire(player, ref, force);
                if (!result.found()) {
                    return List.of("Unknown trigger " + ref);
                }
                if (result.verdict() != null && result.outcome() == TriggerLaunch.Outcome.SKIPPED && !force) {
                    return List.of("Trigger " + ref + " did not fire for " + name + ": " + result.verdict().describe() + " (add force to ignore)");
                }
                return List.of("Trigger " + ref + " for " + name + ": " + String.valueOf(result.outcome()).toLowerCase(java.util.Locale.ROOT));
            }
            default:
                return List.of("Unknown trigger action '" + action + "'; expected " + String.join(", ", ACTIONS));
        }
    }

    List<String> regions(UUID playerOrNull) {
        if (!enabled()) {
            return List.of("Triggers are turned off (feature toggle " + FEATURE + ")");
        }
        List<String> lines = new ArrayList<>();
        Collection<UUID> players = playerOrNull == null ? audience() : List.of(playerOrNull);
        if (players.isEmpty()) {
            return List.of("No players are online");
        }
        for (UUID player : players) {
            Set<String> inside = service.regions().inside(player);
            String dimension = service.regions().dimension(player).map(TbId::toString).orElse("unknown dimension");
            lines.add(server.playerName(player) + " (" + dimension + "): " + (inside.isEmpty() ? "in no trigger region" : String.join(", ", inside)));
            lines.addAll(where(player));
        }
        for (TriggerIndex.Entry entry : service.index().pieceRegions()) {
            lines.add("Piece region " + entry.ref() + ": " + ((TriggerEvent.Region) entry.trigger().event()).piece().describe());
        }
        return lines;
    }

    @Override
    public long gameTime() {
        return server.platform().gameTime();
    }

    @Override
    public long day(UUID player) {
        try {
            return server.online(player).isPresent() ? server.platform().worldView(player, null).day() : gameTime() / 24_000L;
        } catch (RuntimeException e) {
            return gameTime() / 24_000L;
        }
    }

    @Override
    public Collection<UUID> audience() {
        return server.readyPlayers();
    }

    @Override
    public boolean canReceive(UUID player) {
        return player != null && server.online(player).isPresent();
    }

    @Override
    public EvalContext context(UUID player, TbId npc) {
        return server.context(player, npc, null, new HashMap<>(), new SplittableRandom(random.nextLong()));
    }

    @Override
    public TriggerMemory memory(UUID player) {
        return server.requireOnline(player).state().sections().get(TriggerMemory.SECTION);
    }

    @Override
    public TriggerMemory worldMemory() {
        return server.isStarted() ? server.storage().global().sections().get(TriggerMemory.SECTION) : detachedWorld;
    }

    @Override
    public void memoryChanged(UUID playerOrNull) {
        if (playerOrNull == null) {
            if (server.isStarted()) {
                server.storage().global().markDirty();
            }
            return;
        }
        server.online(playerOrNull).ifPresent(online -> online.state().markDirty());
    }

    @Override
    public boolean leaving(UUID player) {
        return server.isLeaving(player);
    }

    @Override
    public boolean inside(UUID player, String structure) {
        return server.platform().sequenceStage().structureAt(player, structure).isPresent();
    }

    @Override
    public boolean alive(UUID player) {
        return server.platform().combatStage().playerAlive(player);
    }

    @Override
    public boolean isQueued(UUID player, String source) {
        return server.startQueue().queuedSources(player).contains(source);
    }

    @Override
    public boolean npcNearby(UUID player, TbId npc) {
        if (npc == null) {
            return true;
        }
        return server.startQueue().resolve(player, new StartQueue.NpcRef.ById(npc)).kind() != NpcHandle.Kind.VIRTUAL;
    }

    @Override
    public TriggerLaunch.Outcome submit(TriggerLaunch launch) {
        StartQueue queue = server.startQueue();
        UUID player = launch.player();
        StartQueue.NpcRef npc = launch.npc() == null ? null : new StartQueue.NpcRef.ById(launch.npc());
        StartQueue.Launch target;
        Runnable before = null;
        if (launch.actionsOnly()) {
            if (launch.actions().isEmpty()) {
                return TriggerLaunch.Outcome.SKIPPED;
            }
            target = new StartQueue.Launch.Actions(launch.actions(), npc == null ? null : queue.resolve(player, npc));
        } else {
            if (launch.start() instanceof Target.Sequence sequence) {
                target = new StartQueue.Launch.Sequence(sequence.sequence());
            } else if (launch.start() instanceof Target.Dialogue dialogue) {
                target = new StartQueue.Launch.Dialogue(dialogue.dialogue(), dialogue.node(), npc, launch.speaker(), launch.itemHandle(), launch.kind());
            } else {
                return TriggerLaunch.Outcome.FAILED;
            }
            if (!launch.actions().isEmpty()) {
                before = () -> {
                    NpcHandle handle = npc == null ? null : queue.resolve(player, npc);
                    ActionRunner.runToEnd(launch.actions(), server.context(player, handle == null ? null : handle.npc(), handle, new HashMap<>(),
                            new SplittableRandom(random.nextLong())));
                };
            }
        }
        StartQueue.StartJob job = new StartQueue.StartJob(player, launch.source(), launch.priority(), policy(launch), launch.expiresAtTick(),
                launch.stillValid(), target, launch.onLaunched(), before, launch.onBegin(), launch.onEnd(), launch.calmUntilTick());
        switch (queue.submit(job)) {
            case LAUNCHED:
                return TriggerLaunch.Outcome.LAUNCHED;
            case QUEUED:
                return TriggerLaunch.Outcome.QUEUED;
            case SKIPPED:
                return TriggerLaunch.Outcome.SKIPPED;
            default:
                return TriggerLaunch.Outcome.FAILED;
        }
    }

    @Override
    public void setDead(UUID player, boolean dead) {
        if (dead) {
            server.startQueue().markDead(player);
        } else {
            server.startQueue().markAlive(player);
        }
    }

    @Override
    public void fired(UUID player, TbId set, String trigger) {
        server.react("trigger listener", () -> TalkboxEvents.GLOBAL.triggerFired(player, set, trigger));
    }

    @Override
    public void debug(String message) {
        server.platform().log().debug(message);
    }

    private void guard(String what, Runnable call) {
        try {
            call.run();
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox " + what + " triggers failed", e);
        }
    }

    private static StartQueue.BusyPolicy policy(TriggerLaunch launch) {
        switch (launch.busy()) {
            case SKIP:
                return StartQueue.BusyPolicy.SKIP;
            case INTERRUPT:
                return StartQueue.BusyPolicy.INTERRUPT;
            default:
                return StartQueue.BusyPolicy.QUEUE;
        }
    }
}
