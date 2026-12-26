package com.craisinlord.talkbox.core.battle.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.battle.BattleAccess;
import com.craisinlord.talkbox.core.battle.BattleDefinition;
import com.craisinlord.talkbox.core.combat.AllyState;
import com.craisinlord.talkbox.core.combat.BattleArea;
import com.craisinlord.talkbox.core.combat.BossView;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.combat.DragonTactics;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class BattleService {
    public static final int CHECK_TICKS = 10;
    public static final int MAX_SERVER_ALLIES = 64;
    public static final int OFFLINE_END_TICKS = 6_000;
    public static final int ENEMY_SEARCH_TICKS = 200;
    public static final int BOSS_GRACE_TICKS = 600;
    public static final int BOSS_GONE_TICKS = 40;
    public static final int LEFTOVER_SWEEP_TICKS = 200;
    public static final double WALK_IN_DISTANCE = 16;
    public static final double STAND_IN_FOLLOW_DISTANCE = 4;
    public static final double AREA_MERGE_DISTANCE = 8;
    public static final TbId BATTLE_STARTED = TbId.talkbox("battle_started");
    public static final TbId BATTLE_WON = TbId.talkbox("battle_won");
    public static final TbId BATTLE_LOST = TbId.talkbox("battle_lost");
    public static final TbId ALLY_DOWNED = TbId.talkbox("ally_downed");
    public static final TbId ALLY_REVIVED = TbId.talkbox("ally_revived");
    public static final TbId BARK_BATTLE_START = TbId.talkbox("battle_start");
    public static final TbId BARK_BOSS_PHASE = TbId.talkbox("boss_phase");
    public static final TbId NPC_ESCAPED = TbId.talkbox("npc_escaped");
    public static final String EFFECT_PORTAL = "portal";
    public static final String EFFECT_NONE = "none";
    public static final String EFFECT_WAYSTONE = "waystone";
    public static final String STANCE_PERCHED = "perched";
    public static final String STANCE_FLYING = "flying";

    private final BattleEnvironment env;
    private final Map<UUID, BattleRun> runs = new LinkedHashMap<>();
    private final Set<String> standIns = new HashSet<>();
    private final Set<String> oldLeftovers = new HashSet<>();
    private boolean loaded;
    private long ticks;

    public BattleService(BattleEnvironment env) {
        this.env = Objects.requireNonNull(env, "env");
    }

    public List<BattleRun> runs() {
        return List.copyOf(runs.values());
    }

    public Optional<BattleRun> activeFor(UUID player) {
        for (BattleRun run : runs.values()) {
            if (run.player().equals(player)) {
                return Optional.of(run);
            }
        }
        return Optional.empty();
    }

    public boolean isStandIn(String entity) {
        return standIns.contains(entity);
    }

    public boolean isAway(TbId npc) {
        for (BattleRun run : runs.values()) {
            for (BattleRun.Spawned spawned : run.spawned()) {
                if (spawned.origin().kind() == BattleDefinition.AllyKind.NPC && spawned.origin().id().equals(npc)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isSpawned(String entity) {
        for (BattleRun run : runs.values()) {
            for (BattleRun.Spawned spawned : run.spawned()) {
                if (spawned.entity().equals(entity)) {
                    return true;
                }
            }
        }
        return false;
    }

    public CombatSide side(TbId npc) {
        Optional<CombatSide> override = env.memory().side(npc);
        if (override.isPresent()) {
            return override.get();
        }
        CombatSpec spec = env.npc(npc).map(NpcDefinition::combat).orElse(null);
        return spec == null ? CombatSide.PLAYER : spec.side();
    }

    public boolean setSide(TbId npc, CombatSide sideOrNull) {
        if (npc == null) {
            return false;
        }
        if (env.memory().side(npc).orElse(null) != sideOrNull) {
            env.memory().side(npc, sideOrNull);
            env.memoryChanged();
        }
        env.sideChanged(npc);
        return true;
    }

    public void escaped(TbId npc, String entity, UUID player, CombatSpec.Escape escape) {
        long now = env.gameTime();
        for (BattleRun run : runs.values()) {
            if (run.spawned().removeIf(each -> each.origin().enemy() && each.entity().equals(entity))) {
                save(run);
            }
        }
        if (escape != null && escape.hides()) {
            int ticks = escape.hideTicks() > 0 || player != null ? escape.hideTicks() : CombatSpec.Escape.DEFAULT_HIDE_TICKS;
            env.memory().hide(npc, new BattleMemory.Hidden(player, ticks > 0 ? now + ticks : 0));
        }
        if (player != null) {
            env.memory().escaped(player, npc);
            env.bark(player, entity, npc, NPC_ESCAPED);
            env.post(player, NPC_ESCAPED);
            env.post(player, TbId.of(npc.namespace(), npc.path() + "/escaped"));
        }
        env.memoryChanged();
    }

    public boolean unhide(TbId npc) {
        if (npc == null || env.memory().hidden(npc).isEmpty()) {
            return false;
        }
        env.memory().hide(npc, null);
        env.memoryChanged();
        return true;
    }

    public boolean hiddenAfterEscape(TbId npc) {
        Optional<BattleMemory.Hidden> found = env.memory().hidden(npc);
        if (found.isEmpty()) {
            return false;
        }
        BattleMemory.Hidden hidden = found.get();
        boolean over = hidden.untilTick() > 0 && env.gameTime() >= hidden.untilTick();
        if (!over) {
            CombatSpec spec = env.npc(npc).map(NpcDefinition::combat).orElse(null);
            CombatSpec.Escape escape = spec == null || spec.downed() == null ? null : spec.downed().escape();
            if (escape == null) {
                over = true;
            } else if (escape.hideUntil() != null && hidden.player() != null && env.isOnline(hidden.player())) {
                over = test(escape.hideUntil(), env.context(hidden.player()));
            }
        }
        if (over) {
            env.memory().hide(npc, null);
            env.memoryChanged();
        }
        return !over;
    }

    public void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        BattleMemory memory = env.memory();
        for (UUID id : memory.runIds()) {
            try {
                BattleRun run = BattleRun.decode(memory.runs().get(id));
                if (env.battle(run.battle()).isEmpty()) {
                    memory.removeRun(id);
                    memory.addLeftover(run.tag());
                    rememberStrays(run);
                    continue;
                }
                runs.put(run.id(), run);
                run.spawned().forEach(spawned -> {
                    if (spawned.standIn()) {
                        standIns.add(spawned.entity());
                    }
                });
            } catch (RuntimeException e) {
                env.debug("Talkbox dropped a stored battle: " + e);
                memory.removeRun(id);
                memory.addLeftover(BattleRun.tag(id));
            }
        }
        env.memoryChanged();
    }

    public void unload() {
        runs.clear();
        standIns.clear();
        oldLeftovers.clear();
        loaded = false;
    }

    public boolean start(UUID player, TbId battleId) {
        load();
        Optional<BattleDefinition> found = env.battle(battleId);
        if (player == null || found.isEmpty()) {
            env.debug("Talkbox cannot start unknown battle " + battleId);
            return false;
        }
        if (!env.combat().supported()) {
            env.debug("Talkbox battles are not supported on this version; " + battleId + " does not start");
            return false;
        }
        if (activeFor(player).isPresent()) {
            env.debug("Talkbox battle " + battleId + " does not start: " + player + " is already in a battle");
            return false;
        }
        BattleDefinition battle = found.get();
        BattleRun run = new BattleRun(UUID.randomUUID(), battleId, player, env.gameTime());
        EvalContext ctx = env.context(player);
        plan(battle, run, ctx);
        runs.put(run.id(), run);
        env.memory().count(player, battleId, 1, 0, 0);
        save(run);
        post(player, battleId, BATTLE_STARTED, "started");
        if (battle.onStart() != null) {
            env.launch(player, battle.onStart());
        }
        env.ordersChanged(player);
        return true;
    }

    private void plan(BattleDefinition battle, BattleRun run, EvalContext ctx) {
        int room = Math.min(battle.maxAllies(), MAX_SERVER_ALLIES - serverAllies());
        Set<TbId> taken = new HashSet<>();
        for (BattleRun other : runs.values()) {
            other.spawned().forEach(spawned -> taken.add(spawned.origin().id()));
            other.pending().forEach(pending -> taken.add(pending.id()));
        }
        for (BattleDefinition.AllyEntry ally : battle.allies()) {
            if (room <= 0) {
                break;
            }
            if (!test(ally.when(), ctx)) {
                continue;
            }
            if (ally.kind() == BattleDefinition.AllyKind.NPC && (env.alreadyAlly(run.player(), ally.id()) || !taken.add(ally.id())
                    || env.memory().side(ally.id()).orElse(null) == CombatSide.HOSTILE || hiddenAfterEscape(ally.id()))) {
                continue;
            }
            int count = Math.min(room, ally.resolve(ctx));
            for (int i = 0; i < count; i++) {
                run.pending().add(new BattleRun.Pending(ally.kind(), ally.id(), ally.role(), false, battle.arrive().spread()));
            }
            room -= count;
        }
        int enemies = 0;
        for (BattleDefinition.EnemySpawn enemy : battle.enemiesSpawn()) {
            if (!test(enemy.when(), ctx)) {
                continue;
            }
            int count = Math.min(BattleDefinition.MAX_ENEMIES - enemies, enemy.resolve(ctx));
            for (int i = 0; i < count; i++) {
                run.pending().addFirst(new BattleRun.Pending(enemy.kind(), enemy.id(), null, true, enemy.spread()));
            }
            enemies += count;
        }
    }

    private static boolean test(Condition condition, EvalContext ctx) {
        try {
            return condition.test(ctx);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private int serverAllies() {
        int count = 0;
        for (BattleRun run : runs.values()) {
            count += run.allyCount();
        }
        return count;
    }

    public boolean end(UUID player, TbId battleId, BattleAccess.Outcome outcome) {
        for (BattleRun run : new ArrayList<>(runs.values())) {
            if (run.player().equals(player) && (battleId == null || run.battle().equals(battleId))) {
                finish(run, outcome);
                return true;
            }
        }
        return false;
    }

    public void tick() {
        load();
        ticks++;
        if (ticks % LEFTOVER_SWEEP_TICKS == 0) {
            sweepLeftovers();
            sweepStrays();
        }
        if (runs.isEmpty() || ticks % CHECK_TICKS != 0) {
            return;
        }
        for (BattleRun run : new ArrayList<>(runs.values())) {
            try {
                tick(run);
            } catch (RuntimeException e) {
                env.debug("Talkbox battle " + run.battle() + " failed: " + e);
            }
        }
    }

    private void sweepLeftovers() {
        BattleMemory memory = env.memory();
        if (!memory.leftovers().isEmpty()) {
            env.combat().removeTagged(Set.copyOf(memory.leftovers()));
        }
        if (ticks % (LEFTOVER_SWEEP_TICKS * 30L) == 0 && !memory.leftovers().isEmpty()) {
            oldLeftovers.forEach(memory::removeLeftover);
            oldLeftovers.clear();
            oldLeftovers.addAll(memory.leftovers());
            env.memoryChanged();
        }
    }

    private void sweepStrays() {
        BattleMemory memory = env.memory();
        if (memory.strays().isEmpty()) {
            return;
        }
        for (String entity : new ArrayList<>(memory.strays())) {
            if (env.combat().state(entity) != AllyState.MISSING) {
                env.combat().remove(entity, EFFECT_NONE);
                memory.removeStray(entity);
                env.memoryChanged();
            }
        }
    }

    private void rememberStrays(BattleRun run) {
        BattleMemory memory = env.memory();
        for (BattleRun.Spawned spawned : run.spawned()) {
            if (spawned.savedWithChunk() && env.combat().state(spawned.entity()) == AllyState.MISSING) {
                memory.addStray(spawned.entity());
            }
        }
        for (String entity : run.lost()) {
            if (env.combat().state(entity) == AllyState.MISSING) {
                memory.addStray(entity);
            }
        }
    }

    private void tick(BattleRun run) {
        Optional<BattleDefinition> found = env.battle(run.battle());
        if (found.isEmpty()) {
            finish(run, BattleAccess.Outcome.LOST);
            return;
        }
        BattleDefinition battle = found.get();
        long now = env.gameTime();
        UUID player = run.player();
        CombatStage combat = env.combat();
        if (!env.isOnline(player)) {
            if (run.offlineSince() < 0) {
                run.offlineSince(now);
            }
            run.leaderPresent(false);
            if (run.spawned().removeIf(each -> each.origin().enemy() && combat.state(each.entity()) == AllyState.DEAD)) {
                save(run);
            }
            if (now - run.offlineSince() > OFFLINE_END_TICKS) {
                finish(run, BattleAccess.Outcome.LOST);
            }
            return;
        }
        run.offlineSince(-1);
        if (battle.timeLimitTicks() > 0 && now - run.startedAt() >= battle.timeLimitTicks()) {
            finish(run, battle.endWhen() == BattleDefinition.EndWhen.MANUAL ? BattleAccess.Outcome.WON : BattleAccess.Outcome.LOST);
            return;
        }
        if (battle.onPlayerDeath() == BattleDefinition.PlayerDeath.RETREAT && !combat.playerAlive(player)) {
            finish(run, BattleAccess.Outcome.LOST);
            return;
        }
        Optional<TbId> playerDimension = env.motion().playerDimension(player);
        if (!run.anchored()) {
            TbId wanted = battle.where().dimension();
            if (wanted != null && playerDimension.isPresent() && !wanted.equals(playerDimension.get())) {
                return;
            }
            String structure = battle.where().structure();
            if (structure != null && !combat.insideStructure(player, structure)) {
                return;
            }
            Vec3 at = battle.where().anchor() == BattleDefinition.Anchor.POS ? battle.where().pos() : env.motion().playerPosition(player);
            run.anchor(wanted != null ? wanted : playerDimension.orElse(null), at, now);
            if (battle.arrive().sequence() != null) {
                env.launch(player, battle.arrive().sequence());
            }
            save(run);
        }
        boolean present = run.dimension() == null || playerDimension.isEmpty() || run.dimension().equals(playerDimension.get());
        boolean strayed = present
                && env.motion().playerPosition(player).distanceTo(run.anchor()) > Math.max(battle.where().radius(), BattleArea.DEFAULT_RADIUS);
        boolean returned = present && !strayed && run.leaderStrayed();
        if (returned || present && !run.leaderPresent() && (run.bossSeen() || !run.spawned().isEmpty())) {
            run.searchUntil(now + ENEMY_SEARCH_TICKS);
        }
        checkSpawned(run, now, present, strayed, returned);
        run.leaderPresent(present);
        run.leaderStrayed(strayed || !present && run.leaderStrayed());
        run.resumed(false);
        if (!present) {
            return;
        }
        arrive(run, battle, now);
        if (checkEnd(run, battle, now)) {
            return;
        }
    }

    private void checkSpawned(BattleRun run, long now, boolean present, boolean strayed, boolean returned) {
        boolean changed = false;
        CombatStage combat = env.combat();
        Iterator<BattleRun.Spawned> iterator = run.spawned().iterator();
        List<BattleRun.Pending> requeue = new ArrayList<>();
        while (iterator.hasNext()) {
            BattleRun.Spawned spawned = iterator.next();
            AllyState state = combat.state(spawned.entity());
            if (!state.present()) {
                boolean lostEnemy = spawned.origin().enemy() && state == AllyState.MISSING;
                if (lostEnemy && strayed) {
                    continue;
                }
                boolean lostTrack = run.resumed() || !run.leaderPresent() || !present;
                if (lostEnemy && spawned.origin().kind() == BattleDefinition.AllyKind.ENTITY && (lostTrack || now < run.searchUntil())) {
                    continue;
                }
                iterator.remove();
                standIns.remove(spawned.entity());
                if (state == AllyState.MISSING && spawned.savedWithChunk()) {
                    run.lost().add(spawned.entity());
                }
                changed = true;
                if (lostTrack && spawned.standIn() || (lostTrack || returned) && lostEnemy) {
                    requeue.add(spawned.origin());
                }
                continue;
            }
            if (state != spawned.last()) {
                if (state == AllyState.DOWNED && !spawned.origin().enemy()) {
                    post(run.player(), run.battle(), ALLY_DOWNED, "ally_downed");
                    env.bark(run.player(), spawned.entity(), spawned.origin().id(), ALLY_DOWNED);
                } else if (state == AllyState.ALIVE && spawned.last() == AllyState.DOWNED && !spawned.origin().enemy()) {
                    env.bark(run.player(), spawned.entity(), spawned.origin().id(), ALLY_REVIVED);
                }
                spawned.last(state);
                changed = true;
            }
        }
        for (int i = requeue.size() - 1; i >= 0; i--) {
            run.pending().addFirst(requeue.get(i));
        }
        if (!requeue.isEmpty()) {
            run.nextArrivalAt(now);
        }
        if (changed) {
            save(run);
        }
    }

    private void arrive(BattleRun run, BattleDefinition battle, long now) {
        boolean changed = false;
        while (!run.pending().isEmpty() && run.pending().peekFirst().enemy()) {
            BattleRun.Pending enemy = run.pending().pollFirst();
            spawn(run, battle, enemy).ifPresent(entity -> run.spawned().add(new BattleRun.Spawned(entity, enemy)));
            changed = true;
        }
        if (!run.pending().isEmpty() && now >= run.nextArrivalAt()) {
            BattleRun.Pending next = run.pending().pollFirst();
            Optional<String> entity = spawn(run, battle, next);
            if (entity.isPresent()) {
                run.spawned().add(new BattleRun.Spawned(entity.get(), next));
                if (next.kind() != BattleDefinition.AllyKind.ENTITY) {
                    standIns.add(entity.get());
                    env.bark(run.player(), entity.get(), next.id(), BARK_BATTLE_START);
                }
            }
            run.nextArrivalAt(now + battle.arrive().delayEachTicks());
            changed = true;
        }
        if (changed) {
            save(run);
            env.ordersChanged(run.player());
        }
    }

    private Optional<String> spawn(BattleRun run, BattleDefinition battle, BattleRun.Pending pending) {
        CombatStage combat = env.combat();
        Vec3 pos = place(run, battle, pending);
        String arrival = pending.enemy() ? EFFECT_NONE : battle.arrive().style().serializedName();
        if (pending.kind() == BattleDefinition.AllyKind.ENTITY) {
            return combat.spawnEntity(pending.id(), new CombatStage.Spawn(run.dimension(), pos, run.tag(), arrival, pending.enemy(), null,
                    pending.enemy() ? run.player() : null));
        }
        Optional<NpcDefinition> npc = env.npc(pending.id());
        if (npc.isEmpty()) {
            return Optional.empty();
        }
        CombatOrders orders = orders(run, battle, npc.get(), pending);
        return combat.spawnNpc(pending.id(), new CombatStage.Spawn(run.dimension(), pos, run.tag(), arrival, pending.enemy(), orders,
                pending.enemy() ? run.player() : null));
    }

    public CombatOrders orders(BattleRun run, BattleDefinition battle, NpcDefinition npc, BattleRun.Pending pending) {
        CombatSpec spec = npc.combat();
        if (pending.enemy()) {
            CombatSpec hostile = (spec == null ? CombatSpec.of(CombatRole.MELEE) : spec).withSide(CombatSide.HOSTILE);
            return new CombatOrders(hostile, null, false, STAND_IN_FOLLOW_DISTANCE, run.battle(), null, null);
        }
        if (spec == null) {
            return null;
        }
        CombatSpec ally = spec.withRole(pending.role()).withSide(CombatSide.PLAYER);
        return new CombatOrders(ally, run.player(), true, STAND_IN_FOLLOW_DISTANCE, run.battle(), battle.enemies(), battle.boss());
    }

    static String leaveEffect(BattleDefinition battle) {
        BattleDefinition.ArriveStyle style = battle.arrive().style();
        if (style == BattleDefinition.ArriveStyle.PORTAL) {
            return EFFECT_PORTAL;
        }
        return style == BattleDefinition.ArriveStyle.WAYSTONE ? EFFECT_WAYSTONE : EFFECT_NONE;
    }

    private Vec3 place(BattleRun run, BattleDefinition battle, BattleRun.Pending pending) {
        Vec3 center = pending.enemy() || battle.where().anchor() == BattleDefinition.Anchor.POS ? run.anchor()
                : env.motion().playerPosition(run.player());
        double angle = env.random().nextDouble() * Math.PI * 2;
        double radius = pending.spread() * Math.sqrt(env.random().nextDouble());
        if (!pending.enemy() && battle.arrive().style() == BattleDefinition.ArriveStyle.WALK) {
            radius = pending.spread() + WALK_IN_DISTANCE;
        }
        return center.add(new Vec3(Math.cos(angle) * radius, 0, Math.sin(angle) * radius));
    }

    private boolean checkEnd(BattleRun run, BattleDefinition battle, long now) {
        CombatStage combat = env.combat();
        if (!battle.boss().isEmpty()) {
            BattleArea area = area(run, battle);
            BossView boss = combat.boss(area, battle.boss());
            run.bossEntity(boss.found() ? boss.entity() : null);
            if (boss.found() && boss.alive()) {
                if (!run.bossSeen()) {
                    run.bossSeen(true);
                    save(run);
                }
                run.bossDied(false);
                run.bossMissingSince(-1);
                if (!run.bossScaled() && battle.bossHealthPerAlly() > 0 && run.pending().isEmpty()) {
                    combat.scaleBoss(area(run, battle), battle.boss(), 1 + battle.bossHealthPerAlly() * run.allyCount());
                    run.bossScaled(true);
                    save(run);
                }
                String stance = bossStance(boss.phase());
                if (stance != null && !stance.equals(run.bossPhase())) {
                    if (run.bossPhase() != null) {
                        barkAll(run, BARK_BOSS_PHASE);
                    }
                    run.bossPhase(stance);
                }
            } else if (battle.endWhen() == BattleDefinition.EndWhen.BOSS_DEAD) {
                if (boss.found()) {
                    run.bossDied(true);
                }
                if (!run.bossDied() && (run.leaderStrayed() || now < run.searchUntil())) {
                    run.bossMissingSince(-1);
                    return false;
                }
                if (run.bossMissingSince() < 0) {
                    run.bossMissingSince(now);
                }
                boolean gone = run.bossSeen() ? now - run.bossMissingSince() >= BOSS_GONE_TICKS : now - run.anchoredAt() >= BOSS_GRACE_TICKS;
                if (gone) {
                    finish(run, BattleAccess.Outcome.WON);
                    return true;
                }
            }
        }
        if (battle.endWhen() == BattleDefinition.EndWhen.ENEMIES_DEAD && !run.hasEnemiesLeft()) {
            finish(run, BattleAccess.Outcome.WON);
            return true;
        }
        return false;
    }

    public BattleArea area(BattleRun run, BattleDefinition battle) {
        List<Vec3> centers = new ArrayList<>();
        if (run.anchor() != null) {
            centers.add(run.anchor());
        }
        if (env.isOnline(run.player())) {
            Optional<TbId> dimension = env.motion().playerDimension(run.player());
            Vec3 at = env.motion().playerPosition(run.player());
            boolean here = run.dimension() == null || dimension.isEmpty() || run.dimension().equals(dimension.get());
            if (here && at != null && (run.anchor() == null || at.distanceTo(run.anchor()) > AREA_MERGE_DISTANCE)) {
                centers.add(at);
            }
        }
        List<String> known = new ArrayList<>();
        if (run.bossEntity() != null) {
            known.add(run.bossEntity());
        }
        for (BattleRun.Spawned spawned : run.spawned()) {
            if (spawned.origin().enemy()) {
                known.add(spawned.entity());
            }
        }
        return new BattleArea(run.dimension(), centers, battle.where().radius(), known);
    }

    static String bossStance(String phase) {
        if (phase == null) {
            return null;
        }
        return DragonTactics.perched(phase) ? STANCE_PERCHED : STANCE_FLYING;
    }

    private void barkAll(BattleRun run, TbId event) {
        for (BattleRun.Spawned spawned : run.spawned()) {
            if (spawned.standIn()) {
                env.bark(run.player(), spawned.entity(), spawned.origin().id(), event);
            }
        }
    }

    private void finish(BattleRun run, BattleAccess.Outcome outcome) {
        if (runs.remove(run.id()) == null) {
            return;
        }
        Optional<BattleDefinition> battle = env.battle(run.battle());
        UUID player = run.player();
        boolean won = outcome == BattleAccess.Outcome.WON;
        if (won) {
            barkAll(run, BATTLE_WON);
        }
        CombatStage combat = env.combat();
        rememberStrays(run);
        String effect = battle.map(BattleService::leaveEffect).orElse(EFFECT_NONE);
        for (BattleRun.Spawned spawned : run.spawned()) {
            standIns.remove(spawned.entity());
            combat.remove(spawned.entity(), spawned.origin().enemy() ? EFFECT_NONE : effect);
        }
        run.spawned().clear();
        run.pending().clear();
        combat.removeTagged(run.tag());
        env.memory().addLeftover(run.tag());
        BattleMemory memory = env.memory();
        memory.removeRun(run.id());
        memory.count(player, run.battle(), 0, won ? 1 : 0, won ? 0 : 1);
        env.memoryChanged();
        post(player, run.battle(), won ? BATTLE_WON : BATTLE_LOST, won ? "won" : "lost");
        battle.ifPresent(b -> {
            if (won && b.onWin() != null) {
                env.launch(player, b.onWin());
            } else if (!won && b.onLose() != null) {
                env.launch(player, b.onLose());
            }
        });
        env.ordersChanged(player);
    }

    public boolean revive(String entity) {
        for (BattleRun run : runs.values()) {
            for (BattleRun.Spawned spawned : run.spawned()) {
                if (spawned.entity().equals(entity) && spawned.last() == AllyState.DOWNED && env.combat().revive(entity)) {
                    spawned.last(AllyState.ALIVE);
                    env.bark(run.player(), entity, spawned.origin().id(), ALLY_REVIVED);
                    save(run);
                    return true;
                }
            }
        }
        return false;
    }

    public BattleAccess access(UUID player) {
        return new BattleAccess() {
            @Override
            public boolean active(TbId battle) {
                return activeFor(player).filter(run -> battle == null || run.battle().equals(battle)).isPresent();
            }

            @Override
            public int started(TbId battle) {
                return env.memory().record(player, battle).started();
            }

            @Override
            public int won(TbId battle) {
                return env.memory().record(player, battle).won();
            }

            @Override
            public int lost(TbId battle) {
                return env.memory().record(player, battle).lost();
            }

            @Override
            public boolean start(TbId battle) {
                return BattleService.this.start(player, battle);
            }

            @Override
            public boolean end(TbId battle, Outcome outcome) {
                return BattleService.this.end(player, battle, outcome);
            }

            @Override
            public CombatSide side(TbId npc) {
                return BattleService.this.side(npc);
            }

            @Override
            public boolean setSide(TbId npc, CombatSide sideOrNull) {
                return BattleService.this.setSide(npc, sideOrNull);
            }

            @Override
            public int escapes(TbId npc) {
                return env.memory().escapes(player, npc);
            }
        };
    }

    private void post(UUID player, TbId battle, TbId generic, String suffix) {
        env.post(player, generic);
        env.post(player, TbId.of(battle.namespace(), battle.path() + "/" + suffix));
    }

    private void save(BattleRun run) {
        if (runs.containsKey(run.id())) {
            JsonObject json = run.encode();
            env.memory().putRun(run.id(), json);
            env.memoryChanged();
        }
    }

    public List<String> describe() {
        List<String> lines = new ArrayList<>();
        if (runs.isEmpty()) {
            lines.add("No battle is running");
        }
        for (BattleRun run : runs.values()) {
            lines.add(run.battle() + " for " + run.player() + ": " + run.spawned().size() + " on the field, " + run.pending().size() + " to come"
                    + (run.anchored() ? " at " + run.anchor() + " in " + run.dimension() : ", waiting for the player"));
        }
        return lines;
    }
}
