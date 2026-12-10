package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.RespawnRule;
import com.craisinlord.talkbox.core.behavior.ShipFrames;
import com.craisinlord.talkbox.core.behavior.server.BehaviorMemory;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.respawn.RespawnMemory;
import com.craisinlord.talkbox.core.respawn.RespawnRequest;
import com.craisinlord.talkbox.core.respawn.RespawnResult;
import com.craisinlord.talkbox.core.trigger.Occurrence;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Predicate;

final class RespawnService implements ServerService {
    static final int CHECK_TICKS = 20;
    static final String LIST = "list";
    static final String NOW = "now";
    static final String CANCEL = "cancel";
    static final List<String> ACTIONS = List.of(LIST, NOW, CANCEL);
    private static final int TICKS_PER_SECOND = 20;
    private static final int MAX_PLACE_DEPTH = 8;

    private final TalkboxServer server;
    private final RespawnMemory detached = new RespawnMemory();
    private final Set<String> forced = new HashSet<>();
    private final Set<String> invalid = new HashSet<>();

    RespawnService(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "respawns";
    }

    @Override
    public void npcChanged(NpcChange change) {
        if (change.rebinds()) {
            forget(change.handle());
        }
    }

    @Override
    public void stop() {
        forced.clear();
        invalid.clear();
    }

    @Override
    public void contentReloaded(ContentSet content) {
        invalid.clear();
    }

    void worldSaved() {
        if (memory().confirmLiving()) {
            changed();
        }
    }

    boolean keepsEquipment(TbId npc, String entity, boolean deliberate) {
        RespawnRule rule = rule(npc);
        return rule != null && !deliberate && !rule.dropEquipment() && !rule.usedUp(life(entity));
    }

    boolean isAlive(TbId npc, Predicate<TbId> tracked) {
        if (npc == null || !memory().hasDead(npc) && !memory().isGone(npc)) {
            return true;
        }
        return tracked.test(npc)
                || server.isStarted() && !server.storage().world().locationsOf(npc).isEmpty();
    }

    boolean died(NpcDeath death, Collection<NpcHandle> others) {
        String entity = death.npc().handle();
        TbId npc = death.npc().npc();
        RespawnRule rule = rule(npc);
        String snapshot = rule == null || death.deliberate() ? null : death.snapshot().get();
        boolean returns = snapshot != null;
        if (returns) {
            Optional<BehaviorMemory.Entry> homes = server.behaviorDied(entity);
            int life = life(entity);
            long day = context(death.npc()).world().day();
            memory().put(entity, new RespawnMemory.Body(npc, life, true, new RespawnMemory.Dead(new PlaceRef.Point(death.pos(), death.dimension()),
                    homes.map(BehaviorMemory.Entry::spawnHome).orElse(null), homes.map(BehaviorMemory.Entry::customHome).orElse(null),
                    death.fell(), server.platform().gameTime() + rule.delayTicks(), day, rule.dawn() ? day + 1 : RespawnMemory.NO_DAY,
                    rule.usedUp(life), snapshot)));
            invalid.remove(entity);
        } else {
            memory().remove(entity);
            if (others.stream().noneMatch(handle -> handle.npc().equals(npc))) {
                memory().markGone(npc);
            }
        }
        changed();
        return returns;
    }

    void announceDeath(NpcDeath death) {
        for (UUID player : server.readyPlayers()) {
            server.triggers().post(player, new Occurrence.NpcDied(death.npc().npc(), player.equals(death.killer())));
        }
    }

    void forget(String entity) {
        forced.remove(entity);
        if (memory().remove(entity)) {
            changed();
        }
    }

    List<NpcHandle> seen(List<NpcHandle> handles) {
        RespawnMemory memory = memory();
        List<NpcHandle> kept = new ArrayList<>(handles.size());
        for (NpcHandle handle : handles) {
            if (handle.kind() != NpcHandle.Kind.ENTITY || check(memory, handle)) {
                kept.add(handle);
            }
        }
        return kept;
    }

    private boolean check(RespawnMemory memory, NpcHandle handle) {
        if (memory.clearGone(handle.npc())) {
            changed();
        }
        Optional<RespawnMemory.Body> found = memory.body(handle.handle());
        if (found.isEmpty()) {
            return true;
        }
        RespawnMemory.Body body = found.get();
        if (!body.npc().equals(handle.npc())) {
            forget(handle.handle());
            return true;
        }
        int life = server.platform().npcLife(handle);
        if (life < body.life() && (body.isDead() || body.confirmed())) {
            server.platform().log().warn("Talkbox removed an outdated copy of " + handle.npc() + " (" + handle.handle() + ")");
            server.platform().removeNpc(handle);
            return false;
        }
        if (life < body.life()) {
            int next = body.life() + 1;
            server.platform().setNpcLife(handle, next);
            memory.put(handle.handle(), body.alive(next, false));
            changed();
        } else if (body.isDead()) {
            server.platform().log().info("Talkbox found " + handle.npc() + " (" + handle.handle() + ") alive and cancelled its respawn");
            forced.remove(handle.handle());
            memory.put(handle.handle(), body.alive(life, false));
            changed();
        }
        return true;
    }

    void tick() {
        for (Map.Entry<String, RespawnMemory.Body> entry : List.copyOf(memory().bodies().entrySet())) {
            RespawnMemory.Body body = entry.getValue();
            if (!body.isDead() || invalid.contains(entry.getKey())) {
                continue;
            }
            try {
                if (forced.contains(entry.getKey()) || isDue(entry.getKey(), body)) {
                    attempt(entry.getKey(), body);
                }
            } catch (RuntimeException e) {
                invalid.add(entry.getKey());
                server.platform().log().error("Talkbox could not respawn " + body.npc(), e);
            }
        }
    }

    private boolean isDue(String entity, RespawnMemory.Body body) {
        RespawnRule rule = rule(body.npc());
        if (rule == null || body.dead().usedUp()) {
            return false;
        }
        ActionContext ctx = context(NpcHandle.entity(body.npc(), entity, -1));
        return body.dead().isDue(server.platform().gameTime(), ctx.world().day()) && rule.when().test(ctx);
    }

    private RespawnResult attempt(String entity, RespawnMemory.Body body) {
        PlaceRef.Point at = place(body);
        int life = body.life() + 1;
        RespawnResult result = server.platform().respawnNpc(new RespawnRequest(body.npc(), entity, body.dead().snapshot(), at.pos(),
                at.dimension(), life));
        if (result == RespawnResult.SPAWNED) {
            forced.remove(entity);
            memory().put(entity, body.alive(life, false));
            memory().clearGone(body.npc());
            changed();
            server.npcReturned();
            for (UUID player : server.readyPlayers()) {
                server.triggers().post(player, new Occurrence.NpcRespawned(body.npc()));
            }
        } else if (result == RespawnResult.INVALID) {
            invalid.add(entity);
        }
        return result;
    }

    private PlaceRef.Point place(RespawnMemory.Body body) {
        RespawnMemory.Dead dead = body.dead();
        RespawnRule rule = rule(body.npc());
        BehaviorPlan plan = server.content().content().npc(body.npc()).map(NpcDefinition::plan).orElse(BehaviorPlan.DEFAULT);
        PlaceRef wanted = rule == null || dead.fell() && rule.atDeath() ? PlaceRef.HOME : rule.at();
        PlaceRef.Point found = resolve(wanted, dead, plan, 0);
        if (found == null) {
            found = home(dead, plan);
        }
        TbId fallback = dead.spawnHome() != null && dead.spawnHome().dimension() != null ? dead.spawnHome().dimension() : dead.place().dimension();
        if (found.onShip()) {
            PlaceRef.Point onShip = found;
            found = ShipFrames.resolve(onShip, fallback).map(pos -> new PlaceRef.Point(pos, onShip.dimension())).orElse(dead.place());
        }
        return found.dimension() == null ? new PlaceRef.Point(found.pos(), fallback) : found;
    }

    private static PlaceRef.Point home(RespawnMemory.Dead dead, BehaviorPlan plan) {
        if (dead.customHome() != null) {
            return dead.customHome();
        }
        if (!plan.home().isSpawn()) {
            return plan.home().point();
        }
        return dead.spawnHome() != null ? dead.spawnHome() : dead.place();
    }

    private static PlaceRef.Point resolve(PlaceRef place, RespawnMemory.Dead dead, BehaviorPlan plan, int depth) {
        if (place == null || depth > MAX_PLACE_DEPTH) {
            return null;
        }
        if (place instanceof PlaceRef.Point point) {
            return point;
        }
        if (place instanceof PlaceRef.Home) {
            return home(dead, plan);
        }
        if (place instanceof PlaceRef.Here) {
            return dead.place();
        }
        if (place instanceof PlaceRef.Named named) {
            return resolve(plan.places().get(named.name()), dead, plan, depth + 1);
        }
        if (place instanceof PlaceRef.Relative relative) {
            PlaceRef.Point base = resolve(relative.base(), dead, plan, depth + 1);
            return base == null ? null : new PlaceRef.Point(base.pos().add(relative.offset()), base.dimension());
        }
        return null;
    }

    List<String> command(String action, TbId npc) {
        switch (action == null ? LIST : action) {
            case LIST:
                return list();
            case NOW:
                return now(npc);
            case CANCEL:
                return cancel(npc);
            default:
                return List.of("Unknown respawn action '" + action + "'; expected " + String.join(", ", ACTIONS));
        }
    }

    private List<String> list() {
        List<String> lines = new ArrayList<>();
        memory().bodies().forEach((entity, body) -> {
            if (body.isDead()) {
                lines.add("  " + body.npc() + " (" + entity + "): " + waiting(entity, body));
            }
        });
        return lines.isEmpty() ? List.of("No NPC is waiting to respawn") : prepend("NPCs waiting to respawn: " + lines.size(), lines);
    }

    private String waiting(String entity, RespawnMemory.Body body) {
        RespawnMemory.Dead dead = body.dead();
        RespawnRule rule = rule(body.npc());
        if (invalid.contains(entity)) {
            return RespawnResult.INVALID.text();
        }
        if (forced.contains(entity)) {
            return "returning as soon as its place is loaded and free";
        }
        if (rule == null) {
            return "its NPC file has no \"respawn\"";
        }
        if (dead.usedUp()) {
            return "used all of its respawns";
        }
        ActionContext ctx = context(NpcHandle.entity(body.npc(), entity, -1));
        if (!dead.isDue(server.platform().gameTime(), ctx.world().day())) {
            return dead.dueDay() != RespawnMemory.NO_DAY ? "returns at dawn"
                    : "returns in " + Math.max(1, (dead.dueTick() - server.platform().gameTime()) / TICKS_PER_SECOND) + " s";
        }
        return rule.when().test(ctx) ? "waiting for its place to be loaded and free" : "waiting for its \"if\" condition";
    }

    private List<String> now(TbId npc) {
        Map<String, RespawnMemory.Body> dead = dead(npc);
        if (dead.isEmpty()) {
            return List.of(memory().isGone(npc) ? npc + " died without a saved body; use /talkbox summon" : npc + " is not waiting to respawn");
        }
        List<String> lines = new ArrayList<>();
        dead.forEach((entity, body) -> {
            invalid.remove(entity);
            forced.add(entity);
            lines.add(npc + " " + attempt(entity, body).text());
        });
        return lines;
    }

    private List<String> cancel(TbId npc) {
        Map<String, RespawnMemory.Body> dead = dead(npc);
        if (dead.isEmpty()) {
            return List.of(npc + " is not waiting to respawn");
        }
        dead.keySet().forEach(entity -> {
            forget(entity);
            server.behaviorForgotten(entity);
        });
        memory().markGone(npc);
        changed();
        return List.of("Cancelled " + dead.size() + (dead.size() == 1 ? " respawn" : " respawns") + " of " + npc);
    }

    List<TbId> waitingNpcs() {
        return memory().bodies().values().stream().filter(RespawnMemory.Body::isDead).map(RespawnMemory.Body::npc).distinct().toList();
    }

    private Map<String, RespawnMemory.Body> dead(TbId npc) {
        Map<String, RespawnMemory.Body> found = new LinkedHashMap<>();
        memory().bodies().forEach((entity, body) -> {
            if (body.isDead() && Objects.equals(body.npc(), npc)) {
                found.put(entity, body);
            }
        });
        return found;
    }

    private static List<String> prepend(String first, List<String> rest) {
        List<String> lines = new ArrayList<>();
        lines.add(first);
        lines.addAll(rest);
        return lines;
    }

    private int life(String entity) {
        return memory().body(entity).map(RespawnMemory.Body::life).orElse(0);
    }

    private RespawnRule rule(TbId npc) {
        return server.content().content().npc(npc).map(found -> found.behavior().respawn()).orElse(null);
    }

    private ActionContext context(NpcHandle handle) {
        return server.npcContext(handle, new SplittableRandom(server.platform().gameTime()));
    }

    private RespawnMemory memory() {
        return server.isStarted() ? server.storage().world().sections().get(RespawnMemory.SECTION) : detached;
    }

    private void changed() {
        if (server.isStarted()) {
            server.storage().world().markDirty();
        }
    }
}
