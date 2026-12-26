package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.combat.AllyState;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatRole;
import com.craisinlord.talkbox.core.combat.CombatSide;
import com.craisinlord.talkbox.core.combat.CombatSpec;
import com.craisinlord.talkbox.core.combat.DragonTactics;
import com.craisinlord.talkbox.core.combat.TargetRules;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.ability.NpcSpells;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.server.PlayerShields;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class NpcCombat {
    public static final int SCAN_TICKS = 10;
    public static final double DEFAULT_HEALTH = 20.0;
    public static final double DEFAULT_ARMOR = 0.0;
    private static final double CHASE_SPEED = 1.15;
    private static final double FOLLOW_SPEED = 1.1;
    private static final double FLEE_SPEED = 1.3;
    private static final double MELEE_REACH = 1.2;
    private static final double KEEP_AWAY = 5.0;
    private static final double SUPPORT_HEAL_SHARE = 0.7;
    private static final double GUARD_RADIUS = 8.0;
    private static final double LEASH_FACTOR = 1.5;
    private static final double CATCH_UP_DISTANCE = 32.0;
    private static final double DRAGON_SEARCH = 192.0;
    private static final double FLAT_SHOT_DISTANCE = 20.0;
    private static final double ARROW_POWER = 2.6;
    private static final double BOLT_POWER = 3.15;
    private static final double TRIDENT_POWER = 2.5;
    private static final double POTION_POWER = 0.75;
    private static final int AGGRESSOR_MEMORY_TICKS = 200;
    private static final int PROJECTILE_LIFE_TICKS = 100;
    private static final int FLEE_TICKS = 30;
    private static final int ARMED_TICKS = 100;
    private static final float KNOCKBACK = 0.3F;
    private static final int SPELL_GAP_TICKS = 20;
    private static final double BODY_REACH = 0.8;
    private static final int LEFTOVER_TICKS = 200;
    private static final int REPATH_TICKS = 5;
    private static final int FAILED_PATH_TICKS = 10;
    private static final int MAX_FAILED_PATHS = 4;
    private static final double NEW_GOAL_DISTANCE_SQUARED = 4;

    private final TalkboxNpcEntity npc;
    private final Map<UUID, Integer> crystalShots = new HashMap<>();
    private final Set<UUID> skippedCrystals = new HashSet<>();
    private final List<Shot> shots = new ArrayList<>();
    private CombatOrders orders;
    private Entity target;
    private int scanIn;
    private int attackIn;
    private int fleeTicks;
    private int armedTicks;
    private Vec3 fleeFrom;
    private static final int ESCAPE_PARTICLES = 24;
    private static final double ESCAPE_WITNESS_RANGE = 32.0;
    private boolean downed;
    private long downedUntil;
    private String poseBeforeDowned = "";
    private boolean weaponGiven;
    private boolean statsApplied;
    private int leftoverTicks;
    private int repathIn;
    private int failedPaths;
    private Vec3 pathGoal = Vec3.ZERO;
    private int healScanIn;
    private String dragonPhase;

    private record Shot(Entity projectile, long expires) {}

    private final NpcSpells spells;
    private int spellGap;

    public NpcCombat(TalkboxNpcEntity npc) {
        this.npc = npc;
        this.spells = new NpcSpells(npc);
    }

    public CombatOrders orders() {
        return orders;
    }

    public boolean engaged() {
        return orders != null;
    }

    public boolean fighting() {
        return orders != null && !downed && (target != null || fleeTicks > 0);
    }

    public boolean downed() {
        return downed;
    }

    public Entity target() {
        return target;
    }

    public CombatSide side() {
        return orders == null ? null : orders.side();
    }

    public AllyState state() {
        if (!npc.isAlive()) {
            return AllyState.DEAD;
        }
        return downed ? AllyState.DOWNED : AllyState.ALIVE;
    }

    public void engage(CombatOrders replacement) {
        boolean fresh = orders == null;
        orders = replacement;
        scanIn = 0;
        leftoverTicks = 0;
        resetPath();
        applyStats(replacement.spec(), fresh);
        applyWeapon(replacement.spec());
        spells.use(replacement.spec().spells());
        npc.keepTicking();
    }

    public void disengage() {
        armedTicks = 0;
        npc.setAggressive(false);
        if (orders == null) {
            restoreBody();
            return;
        }
        if (downed) {
            standUp(false);
        }
        orders = null;
        target = null;
        fleeTicks = 0;
        spells.clear();
        npc.riding().endCombat();
        npc.setTarget(null);
        npc.getNavigation().stop();
        restoreBody();
        discardShots();
    }

    public boolean weaponGiven() {
        return weaponGiven;
    }

    public boolean statsApplied() {
        return statsApplied;
    }

    public void loaded(boolean stats, boolean weapon) {
        statsApplied = stats;
        weaponGiven = weapon;
    }

    public boolean keepsWeapon(ItemStack replacement) {
        if (weaponGiven && orders != null && replacement.isEmpty()) {
            return true;
        }
        weaponGiven = false;
        return false;
    }

    private void restoreBody() {
        if (weaponGiven) {
            npc.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            weaponGiven = false;
        }
        if (statsApplied) {
            setBase(Attributes.MAX_HEALTH, DEFAULT_HEALTH);
            setBase(Attributes.ARMOR, DEFAULT_ARMOR);
            if (npc.getHealth() > npc.getMaxHealth()) {
                npc.setHealth(npc.getMaxHealth());
            }
            statsApplied = false;
        }
    }

    private void applyStats(CombatSpec spec, boolean fresh) {
        boolean wasFull = npc.getHealth() >= npc.getMaxHealth();
        setBase(Attributes.MAX_HEALTH, spec.health());
        setBase(Attributes.ARMOR, spec.armor());
        statsApplied = true;
        if (fresh && wasFull || npc.getHealth() > npc.getMaxHealth()) {
            npc.setHealth(npc.getMaxHealth());
        }
    }

    private void setBase(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = npc.getAttribute(attribute);
        if (instance != null && instance.getBaseValue() != value) {
            instance.setBaseValue(value);
        }
    }

    private void applyWeapon(CombatSpec spec) {
        TbId weapon = spec.weaponOrDefault();
        Item wanted = weapon == null ? null : BuiltInRegistries.ITEM.getOptional(McIds.toLocation(weapon)).orElse(null);
        if (weaponGiven) {
            if (wanted != null && npc.getMainHandItem().is(wanted)) {
                return;
            }
            npc.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            weaponGiven = false;
        }
        if (wanted == null || !npc.getMainHandItem().isEmpty()) {
            return;
        }
        npc.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(wanted));
        npc.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        weaponGiven = true;
    }

    public boolean blocksDamage(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return downed || npc.getTags().contains(CombatTags.AWAY);
    }

    public void afterHurt(DamageSource source) {
        if (orders == null || downed) {
            return;
        }
        CombatSpec.Downed rule = orders.spec().downed();
        if (rule == null || npc.isRemoved()) {
            return;
        }
        float max = npc.getMaxHealth();
        if (rule.shouldGoDown(npc.getHealth(), max)) {
            npc.setHealth(rule.threshold(max));
            if (rule.escapes()) {
                escape(rule.escape(), source);
            } else {
                goDown(rule);
            }
        }
    }

    private void escape(CombatSpec.Escape escape, DamageSource source) {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        escapeEffect(level, npc.position(), escape.effect());
        ServerPlayer player = escapeWitness(level, source);
        npc.setHealth(npc.getMaxHealth());
        boolean handled = false;
        if (Talkbox.isInitialized()) {
            TalkboxRuntime runtime = Talkbox.runtime();
            Optional<NpcHandle> handle = runtime.bindings().handle(npc);
            if (handle.isPresent()) {
                UUID witness = player == null ? null : player.getUUID();
                runtime.safely("onNpcEscaped", hooks -> hooks.onNpcEscaped(handle.get(), witness));
                handled = true;
            }
        }
        if (!handled) {
            disengage();
            npc.discard();
        } else if (orders != null && !npc.isRemoved()) {
            disengage();
        }
    }

    public static void escapeEffect(ServerLevel level, Vec3 at, String effect) {
        if (CombatSpec.Escape.SMOKE.equals(effect)) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, ESCAPE_PARTICLES, 0.4, 0.8, 0.4, 0.02);
            level.sendParticles(ParticleTypes.POOF, at.x, at.y + 1.0, at.z, ESCAPE_PARTICLES, 0.4, 0.8, 0.4, 0.05);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 1.0F, 0.8F);
        } else if (CombatSpec.Escape.PORTAL.equals(effect)) {
            level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, ESCAPE_PARTICLES * 3, 0.4, 0.8, 0.4, 0.4);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.8F, 1.0F);
        }
    }

    private ServerPlayer escapeWitness(ServerLevel level, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer attacker) {
            return attacker;
        }
        if (npc.getLastHurtByMob() instanceof ServerPlayer attacker) {
            return attacker;
        }
        if (orders != null && orders.leader() != null && level.getPlayerByUUID(orders.leader()) instanceof ServerPlayer leader) {
            return leader;
        }
        return level.getNearestPlayer(npc, ESCAPE_WITNESS_RANGE) instanceof ServerPlayer nearest ? nearest : null;
    }

    private void goDown(CombatSpec.Downed rule) {
        downed = true;
        downedUntil = rule.recovers() ? npc.level().getGameTime() + rule.recoverAfterTicks() : Long.MAX_VALUE;
        poseBeforeDowned = npc.behaviorPose();
        npc.setBehaviorPose(TalkboxNpcEntity.POSE_KNEEL);
        npc.getNavigation().stop();
        target = null;
        fleeTicks = 0;
    }

    public boolean revive() {
        if (!downed) {
            return false;
        }
        standUp(true);
        return true;
    }

    private void standUp(boolean heal) {
        downed = false;
        npc.setBehaviorPose(poseBeforeDowned.isEmpty() ? null : poseBeforeDowned);
        poseBeforeDowned = "";
        if (heal && orders != null && orders.spec().downed() != null) {
            npc.setHealth(orders.spec().downed().recoveredHealth(npc.getMaxHealth()));
        }
        scanIn = 0;
    }

    public void tick() {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        if (orders == null) {
            if ((statsApplied || weaponGiven) && ++leftoverTicks >= LEFTOVER_TICKS) {
                restoreBody();
            }
            return;
        }
        expireShots(level);
        armedTicks = target != null && !downed ? ARMED_TICKS : Math.max(0, armedTicks - 1);
        npc.setAggressive(armedTicks > 0 && !downed);
        if (attackIn > 0) {
            attackIn--;
        }
        if (spellGap > 0) {
            spellGap--;
        }
        if (repathIn > 0) {
            repathIn--;
        }
        if (downed) {
            if (level.getGameTime() >= downedUntil) {
                standUp(true);
            } else {
                npc.getNavigation().stop();
            }
            return;
        }
        if (npc.isTalking()) {
            return;
        }
        if (--scanIn <= 0) {
            scanIn = SCAN_TICKS;
            Entity previous = target;
            scan(level);
            if (target != previous) {
                resetPath();
            }
        }
        if (fleeTicks > 0) {
            fleeTicks--;
            flee();
            return;
        }
        if (target != null && !valid(target, level)) {
            target = null;
        }
        if (target == null) {
            npc.setTarget(null);
            castSpell(null);
            if (orders.spec().role() == CombatRole.SUPPORT) {
                support(level, null);
            }
            if (orders.followLeader()) {
                npc.riding().bringBack(target, leader(level));
            }
            if (npc.riding().combat(null, leader(level))) {
                return;
            }
            followLeader(level);
            return;
        }
        npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (target instanceof LivingEntity living) {
            npc.setTarget(living instanceof Player || living instanceof Mob ? living : null);
        }
        if (orders.followLeader()) {
            npc.riding().bringBack(target, leader(level));
        }
        boolean airborne = npc.riding().combat(target, leader(level));
        if (castSpell(target)) {
            return;
        }
        if (airborne) {
            if (orders.spec().role().shoots()) {
                shooter(level, false);
            } else if (orders.spec().role() == CombatRole.SUPPORT) {
                support(level, target);
            }
            return;
        }
        switch (orders.spec().role()) {
            case RANGED:
            case CASTER:
                shooter(level, true);
                break;
            case SUPPORT:
                support(level, target);
                break;
            default:
                melee();
                break;
        }
    }

    private boolean castSpell(Entity enemy) {
        if (!spells.any() || spellGap > 0) {
            return false;
        }
        if (spells.tryCast(enemy, orders.spec().range(), share -> hurtAlly((ServerLevel) npc.level(), share))) {
            spellGap = SPELL_GAP_TICKS;
            attackIn = Math.max(attackIn, SPELL_GAP_TICKS / 2);
            npc.swing(InteractionHand.MAIN_HAND);
            return true;
        }
        return false;
    }

    private boolean valid(Entity entity, ServerLevel level) {
        if (!entity.isAlive() || entity.isRemoved() || entity.level() != level) {
            return false;
        }
        if (entity instanceof TalkboxNpcEntity other && other.combat().downed()) {
            return false;
        }
        double limit = Math.max(orders.spec().range(), targetsDragon(entity) ? DRAGON_SEARCH : 0) * LEASH_FACTOR;
        Player leader = leader(level);
        if (leader != null && orders.followLeader() && leader.distanceTo(npc) > limit) {
            return false;
        }
        return npc.distanceTo(entity) <= limit || entity instanceof EnderDragon || entity instanceof EndCrystal;
    }

    private static boolean targetsDragon(Entity entity) {
        return entity instanceof EnderDragon || entity instanceof EndCrystal;
    }

    private Player leader(ServerLevel level) {
        if (orders.leader() == null) {
            return null;
        }
        Player player = level.getPlayerByUUID(orders.leader());
        return player != null && player.isAlive() ? player : null;
    }

    private void scan(ServerLevel level) {
        CombatSpec spec = orders.spec();
        EnderDragon dragon = dragon(level);
        if (dragon != null) {
            dragonPhase = DragonPhases.name(dragon);
            if (avoidDanger(level, dragon)) {
                return;
            }
            DragonTactics.Focus focus = DragonTactics.focus(spec.role(), dragonPhase, 0);
            if (focus == DragonTactics.Focus.DRAGON || spec.role().shoots()) {
                List<EndCrystal> crystals = spec.role().shoots() ? crystals(level) : List.of();
                focus = DragonTactics.focus(spec.role(), dragonPhase, crystals.size());
                if (focus == DragonTactics.Focus.CRYSTALS) {
                    target = nearest(crystals);
                    return;
                }
                if (focus == DragonTactics.Focus.DRAGON) {
                    target = dragon;
                    return;
                }
            }
            if (target == dragon) {
                target = null;
            }
        } else {
            dragonPhase = null;
        }
        Entity best = null;
        int bestWeight = 0;
        double bestDistance = Double.MAX_VALUE;
        double range = spec.range();
        AABB box = npc.getBoundingBox().inflate(range, Math.max(4.0, range * 0.5), range);
        Player leader = leader(level);
        for (Entity entity : level.getEntities(npc, box, entity -> entity.isAlive() && (entity instanceof LivingEntity || entity instanceof EndCrystal))) {
            if (entity instanceof EnderDragon) {
                continue;
            }
            TargetRules.Priority priority = TargetRules.priority(orders, candidate(entity, leader));
            if (priority == TargetRules.Priority.NONE) {
                continue;
            }
            if (spec.role() == CombatRole.GUARD && priority != TargetRules.Priority.AGGRESSOR && leader != null
                    && entity.distanceTo(leader) > GUARD_RADIUS) {
                continue;
            }
            double distance = npc.distanceToSqr(entity);
            if (priority.weight() > bestWeight || priority.weight() == bestWeight && distance < bestDistance) {
                best = entity;
                bestWeight = priority.weight();
                bestDistance = distance;
            }
        }
        target = best;
    }

    private TargetRules.Candidate candidate(Entity entity, Player leader) {
        boolean aggressor = aggressor(entity, leader);
        if (entity instanceof Player player) {
            boolean friendly = player.isCreative() || player.isSpectator() || PlayerShields.covers(player);
            return new TargetRules.Candidate(TargetRules.PLAYER_TYPE, tag -> false, CombatSide.PLAYER, true, aggressor, friendly);
        }
        TbId type = McIds.fromLocation(EntityType.getKey(entity.getType()));
        if (entity instanceof TalkboxNpcEntity other) {
            CombatSide side = other.combat().side();
            if (side == null && other.getTags().contains(CombatTags.ENEMY)) {
                side = CombatSide.HOSTILE;
            }
            boolean friendly = side == null || other.combat().downed() || other.getTags().contains(CombatTags.AWAY);
            return new TargetRules.Candidate(type, tag -> false, side, false, aggressor && side != null, friendly);
        }
        Set<String> tags = entity.getTags();
        boolean friendly = tags.contains(CombatTags.ALLY) || leader != null && entity instanceof OwnableEntity owned
                && leader.getUUID().equals(owned.getOwnerUUID());
        CombatSide side = tags.contains(CombatTags.ENEMY) ? CombatSide.HOSTILE : null;
        return new TargetRules.Candidate(type, tagTest(entity), side, false, aggressor, friendly);
    }

    private static Predicate<TbId> tagTest(Entity entity) {
        return tag -> entity.getType().is(TagKey.create(Registries.ENTITY_TYPE, McIds.toLocation(tag)));
    }

    private boolean aggressor(Entity entity, Player leader) {
        int now = npc.tickCount;
        if (entity == npc.getLastHurtByMob() && now - npc.getLastHurtByMobTimestamp() < AGGRESSOR_MEMORY_TICKS) {
            return true;
        }
        if (leader != null && entity == leader.getLastHurtByMob() && leader.tickCount - leader.getLastHurtByMobTimestamp() < AGGRESSOR_MEMORY_TICKS) {
            return true;
        }
        if (entity instanceof Mob mob && mob.getTarget() != null) {
            LivingEntity victim = mob.getTarget();
            if (victim == npc || victim == leader) {
                return true;
            }
            if (victim instanceof TalkboxNpcEntity other && other.combat().side() == orders.side()) {
                return true;
            }
            return orders.side() == CombatSide.PLAYER && victim instanceof Player;
        }
        return false;
    }

    private EnderDragon dragon(ServerLevel level) {
        for (EnderDragon dragon : level.getDragons()) {
            if (!dragon.isAlive() || dragon.distanceTo(npc) > DRAGON_SEARCH) {
                continue;
            }
            TbId type = TargetRules.ENDER_DRAGON;
            boolean wanted = orders.boss().matches(type, tagTest(dragon)) || orders.enemies().matches(type, tagTest(dragon))
                    || orders.spec().targets().matches(type, tagTest(dragon)) || orders.side() == CombatSide.PLAYER && aggressor(dragon, leader(level));
            if (wanted && !orders.avoids(type, tagTest(dragon))) {
                return dragon;
            }
        }
        return null;
    }

    private List<EndCrystal> crystals(ServerLevel level) {
        AABB box = npc.getBoundingBox().inflate(DragonTactics.CRYSTAL_RANGE, DragonTactics.CRYSTAL_RANGE, DragonTactics.CRYSTAL_RANGE);
        return level.getEntitiesOfClass(EndCrystal.class, box, crystal -> crystal.isAlive() && !skippedCrystals.contains(crystal.getUUID())
                && !orders.avoids(TargetRules.END_CRYSTAL, tag -> false));
    }

    private Entity nearest(List<? extends Entity> entities) {
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : entities) {
            double distance = npc.distanceToSqr(entity);
            if (distance < bestDistance) {
                best = entity;
                bestDistance = distance;
            }
        }
        return best;
    }

    private boolean avoidDanger(ServerLevel level, EnderDragon dragon) {
        AABB box = npc.getBoundingBox().inflate(12.0, 6.0, 12.0);
        for (AreaEffectCloud cloud : level.getEntitiesOfClass(AreaEffectCloud.class, box, cloud -> cloud.getOwner() instanceof EnderDragon)) {
            double distance = Math.sqrt(horizontalDistanceSqr(npc.position(), cloud.position()));
            if (DragonTactics.inBreath(distance, cloud.getRadius())) {
                startFleeing(cloud.position());
                return true;
            }
        }
        if (DragonTactics.inChargePath(dragonPhase, npc.distanceTo(dragon))) {
            startFleeing(dragon.position());
            return true;
        }
        return false;
    }

    private static double horizontalDistanceSqr(Vec3 a, Vec3 b) {
        double dx = a.x - b.x;
        double dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    private void startFleeing(Vec3 from) {
        fleeFrom = from;
        fleeTicks = FLEE_TICKS;
        target = null;
        resetPath();
    }

    private void resetPath() {
        repathIn = 0;
        failedPaths = 0;
    }

    private void pathTo(double x, double y, double z, double speed) {
        if (waitsToRepath(x, y, z) || airborne()) {
            return;
        }
        pathGoal = new Vec3(x, y, z);
        PathNavigation navigation = npc.getNavigation();
        pathed(navigation, navigation.moveTo(x, y, z, speed));
    }

    private void pathTo(Entity entity, double speed) {
        if (waitsToRepath(entity.getX(), entity.getY(), entity.getZ()) || airborne()) {
            return;
        }
        pathGoal = entity.position();
        PathNavigation navigation = npc.getNavigation();
        pathed(navigation, navigation.moveTo(entity, speed));
    }

    private boolean waitsToRepath(double x, double y, double z) {
        return repathIn > 0 && (failedPaths == 0 || pathGoal.distanceToSqr(x, y, z) <= NEW_GOAL_DISTANCE_SQUARED);
    }

    private boolean airborne() {
        return !npc.onGround() && !npc.isInWaterOrBubble() && !npc.isInLava() && !npc.isPassenger();
    }

    private void pathed(PathNavigation navigation, boolean moving) {
        Path path = navigation.getPath();
        if (moving && path != null && path.canReach()) {
            failedPaths = 0;
            repathIn = REPATH_TICKS;
            return;
        }
        failedPaths = Math.min(MAX_FAILED_PATHS, failedPaths + 1);
        repathIn = FAILED_PATH_TICKS * failedPaths;
    }

    private void flee() {
        if (fleeFrom == null) {
            fleeTicks = 0;
            return;
        }
        Vec3 away = npc.position().subtract(fleeFrom);
        Vec3 flat = new Vec3(away.x, 0, away.z);
        if (flat.lengthSqr() < 1.0E-4) {
            flat = new Vec3(1, 0, 0);
        }
        Vec3 goal = npc.position().add(flat.normalize().scale(8.0));
        pathTo(goal.x, goal.y, goal.z, FLEE_SPEED);
    }

    private void followLeader(ServerLevel level) {
        Player leader = leader(level);
        if (leader == null || !orders.followLeader()) {
            if (!orders.followLeader()) {
                return;
            }
            npc.getNavigation().stop();
            return;
        }
        double keep = orders.followDistance() + (orders.spec().role() == CombatRole.SUPPORT ? 2.0 : 0.0);
        double distance = npc.distanceTo(leader);
        if (distance > CATCH_UP_DISTANCE) {
            Vec3 behind = leader.position().add(npc.position().subtract(leader.position()).normalize().scale(keep));
            Vec3 spot = new Vec3(behind.x, leader.getY(), behind.z);
            if (!level.noCollision(npc, npc.getDimensions(npc.getPose()).makeBoundingBox(spot))) {
                spot = leader.position();
            }
            if (!npc.riding().teleport(spot.x, spot.y, spot.z)) {
                npc.teleportTo(spot.x, spot.y, spot.z);
            }
            npc.getNavigation().stop();
            resetPath();
        } else if (distance > keep + 2.0) {
            pathTo(leader, FOLLOW_SPEED);
        } else if (distance < keep) {
            npc.getNavigation().stop();
            npc.getLookControl().setLookAt(leader, 10.0F, 10.0F);
        }
    }

    private void melee() {
        if (attackIn <= 0 && openingMove(target)) {
            attackIn = orders.spec().attackCooldownTicks();
            return;
        }
        if (!inReach(target)) {
            pathTo(chaseX(target), chaseY(target), chaseZ(target), CHASE_SPEED);
            return;
        }
        npc.getNavigation().stop();
        if (attackIn <= 0) {
            attackIn = orders.spec().attackCooldownTicks();
            attack(target);
        }
    }

    private static double chaseX(Entity target) {
        return target.getX();
    }

    private static double chaseY(Entity target) {
        return target instanceof EnderDragon ? target.getY() - 1.0 : target.getY();
    }

    private static double chaseZ(Entity target) {
        return target.getZ();
    }

    private boolean inReach(Entity entity) {
        double extra = MELEE_REACH;
        if (orders.spec().betterCombat()) {
            ItemStack weapon = npc.getMainHandItem();
            extra = AbilityHooks.melee().map(hook -> Math.max(MELEE_REACH, hook.reach(npc, weapon) - BODY_REACH)).orElse(MELEE_REACH);
        }
        AABB reach = npc.getBoundingBox().inflate(extra, 0.5, extra);
        if (entity instanceof EnderDragon dragon) {
            for (EnderDragonPart part : dragon.getSubEntities()) {
                if (reach.intersects(part.getBoundingBox())) {
                    return true;
                }
            }
            return false;
        }
        return reach.intersects(entity.getBoundingBox());
    }

    private void attack(Entity victim) {
        npc.swing(InteractionHand.MAIN_HAND);
        if (customAttack(victim)) {
            return;
        }
        float damage = (float) orders.spec().attackDamage();
        if (orders.spec().betterCombat() && !(victim instanceof EnderDragon) && styledAttack(victim, damage)) {
            finishingMove(victim, damage);
            return;
        }
        DamageSource source = npc.damageSources().mobAttack(npc);
        if (victim instanceof EnderDragon dragon) {
            EnderDragonPart closest = null;
            double best = Double.MAX_VALUE;
            for (EnderDragonPart part : dragon.getSubEntities()) {
                double distance = part.distanceToSqr(npc);
                if (distance < best) {
                    best = distance;
                    closest = part;
                }
            }
            if (closest != null) {
                dragon.hurt(closest, source, damage);
            }
            return;
        }
        if (victim.hurt(source, damage) && victim instanceof LivingEntity living) {
            living.knockback(KNOCKBACK, npc.getX() - living.getX(), npc.getZ() - living.getZ());
            WeaponEffects.apply(npc, npc.getMainHandItem(), living, source);
        }
        finishingMove(victim, damage);
    }

    private boolean openingMove(Entity victim) {
        ItemStack weapon = npc.getMainHandItem();
        if (!orders.spec().fightClub() || orders.spec().onAttack() != null || weapon.isEmpty() || targetsDragon(victim)) {
            return false;
        }
        return AbilityHooks.moves().map(hook -> {
            try {
                return hook.open(npc, weapon, victim, (float) orders.spec().attackDamage(), this::strikes);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }).orElse(false);
    }

    private void finishingMove(Entity victim, float damage) {
        ItemStack weapon = npc.getMainHandItem();
        if (!orders.spec().fightClub() || weapon.isEmpty()) {
            return;
        }
        AbilityHooks.moves().ifPresent(hook -> {
            try {
                hook.landed(npc, weapon, victim, damage, this::strikes);
            } catch (RuntimeException | LinkageError e) {
                return;
            }
        });
    }

    public boolean strikes(Entity entity) {
        if (orders == null || !(npc.level() instanceof ServerLevel level) || !entity.isAlive() || entity == npc) {
            return false;
        }
        TargetRules.Verdict verdict = TargetRules.judge(orders, candidate(entity, leader(level)));
        return verdict == TargetRules.Verdict.ATTACK
                || verdict == TargetRules.Verdict.IGNORE && orders.side() == CombatSide.PLAYER && entity instanceof Enemy;
    }

    public boolean spares(Entity entity) {
        return orders != null && entity != npc && npc.level() instanceof ServerLevel level
                && TargetRules.judge(orders, candidate(entity, leader(level))) == TargetRules.Verdict.NEVER;
    }

    private boolean styledAttack(Entity victim, float damage) {
        ItemStack weapon = npc.getMainHandItem();
        if (weapon.isEmpty()) {
            return false;
        }
        return AbilityHooks.melee().map(hook -> {
            try {
                return hook.attack(npc, weapon, victim, damage);
            } catch (RuntimeException | LinkageError e) {
                return false;
            }
        }).orElse(false);
    }

    private boolean customAttack(Entity victim) {
        TbId event = orders.spec().onAttack();
        return event != null && NpcAttackHooks.post(npc, victim, event, orders);
    }

    private void shooter(ServerLevel level, boolean move) {
        CombatSpec spec = orders.spec();
        double distance = npc.distanceTo(target);
        boolean far = targetsDragon(target) ? distance > DragonTactics.CRYSTAL_RANGE * 0.5 : distance > spec.range() * 0.8;
        boolean sees = npc.getSensing().hasLineOfSight(target);
        if (!move) {
            npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
        } else if (far || !sees && !targetsDragon(target)) {
            pathTo(target.getX(), target instanceof EndCrystal ? npc.getY() : target.getY(), target.getZ(), CHASE_SPEED);
        } else if (distance < KEEP_AWAY && !targetsDragon(target)) {
            Vec3 away = npc.position().subtract(target.position()).normalize().scale(4.0);
            pathTo(npc.getX() + away.x, npc.getY(), npc.getZ() + away.z, CHASE_SPEED);
        } else {
            npc.getNavigation().stop();
        }
        int cooldown = spec.role() == CombatRole.CASTER && spec.projectile() != null ? spec.projectile().cooldownTicks() : spec.attackCooldownTicks();
        if (attackIn > 0 || !sees && !(target instanceof EndCrystal)) {
            return;
        }
        attackIn = cooldown;
        npc.swing(InteractionHand.MAIN_HAND);
        if (customAttack(target)) {
            return;
        }
        if (spec.role() == CombatRole.CASTER && spec.projectile() != null) {
            cast(level, spec.projectile());
        } else if (spec.role() != CombatRole.CASTER) {
            shoot(level, spec);
        }
        if (target instanceof EndCrystal crystal) {
            int count = crystalShots.merge(crystal.getUUID(), 1, Integer::sum);
            if (count >= DragonTactics.CRYSTAL_SHOTS_BEFORE_SKIP) {
                skippedCrystals.add(crystal.getUUID());
                target = null;
            }
        }
    }

    private Vec3 aimPoint(Entity victim) {
        if (victim instanceof EndCrystal) {
            return victim.position().add(0, 1.0, 0);
        }
        return new Vec3(victim.getX(), victim.getY(0.5), victim.getZ());
    }

    private void shoot(ServerLevel level, CombatSpec spec) {
        TbId weapon = spec.weaponOrDefault();
        Vec3 from = npc.getEyePosition();
        Vec3 to = aimPoint(target);
        Vec3 delta = to.subtract(from);
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        boolean flat = targetsDragon(target) || horizontal > FLAT_SHOT_DISTANCE || Math.abs(delta.y) > horizontal;
        AbstractArrow arrow;
        double power;
        if (CombatSpec.TRIDENT.equals(weapon)) {
            arrow = new ThrownTrident(level, npc, new ItemStack(Items.TRIDENT));
            power = TRIDENT_POWER;
            npc.playSound(SoundEvents.TRIDENT_THROW.value(), 1.0F, 1.0F);
        } else {
            ItemStack held = npc.getMainHandItem();
            arrow = new Arrow(level, npc, new ItemStack(Items.ARROW), held.isEmpty() ? null : held.copy());
            power = CombatSpec.CROSSBOW.equals(weapon) ? BOLT_POWER : ARROW_POWER;
            npc.playSound(CombatSpec.CROSSBOW.equals(weapon) ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, 1.0F, 1.0F);
        }
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        arrow.setPos(from.x, from.y - 0.1, from.z);
        double dy = flat ? delta.y : delta.y + horizontal * 0.2;
        if (flat) {
            arrow.setNoGravity(true);
        }
        arrow.shoot(delta.x, dy, delta.z, (float) power, 1.0F);
        arrow.setBaseDamage(spec.attackDamage() / power);
        launch(level, arrow);
    }

    private void cast(ServerLevel level, CombatSpec.Projectile projectile) {
        ResourceLocation id = McIds.toLocation(projectile.entity());
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null) {
            return;
        }
        Entity created = type.create(level);
        if (!(created instanceof Projectile shot)) {
            if (created != null) {
                created.discard();
            }
            return;
        }
        Vec3 from = npc.getEyePosition();
        Vec3 delta = aimPoint(target).subtract(from);
        shot.setOwner(npc);
        shot.moveTo(from.x, from.y - 0.1, from.z, npc.getYRot(), npc.getXRot());
        if (targetsDragon(target) || shot.isNoGravity()) {
            shot.setNoGravity(true);
        }
        shot.shoot(delta.x, delta.y, delta.z, (float) projectile.speed(), 1.0F);
        if (shot instanceof AbstractArrow arrow && projectile.damage() > 0) {
            arrow.setBaseDamage(projectile.damage() / projectile.speed());
        }
        npc.playSound(SoundEvents.BLAZE_SHOOT, 0.8F, 1.0F);
        launch(level, shot);
    }

    private void support(ServerLevel level, Entity hostile) {
        if (attackIn > 0) {
            if (hostile != null) {
                keepBack(hostile);
            }
            return;
        }
        if (hostile == null && --healScanIn > 0) {
            return;
        }
        healScanIn = SCAN_TICKS;
        LivingEntity hurt = hurtAlly(level);
        if (hurt != null) {
            attackIn = orders.spec().attackCooldownTicks() * 2;
            throwPotion(level, hurt, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HEALING));
            return;
        }
        if (hostile != null) {
            keepBack(hostile);
            if (customAttack(hostile)) {
                attackIn = orders.spec().attackCooldownTicks() * 2;
                return;
            }
            attackIn = orders.spec().attackCooldownTicks() * 2;
            throwPotion(level, hostile, PotionContents.createItemStack(Items.SPLASH_POTION, Potions.SLOWNESS));
        }
    }

    private void keepBack(Entity hostile) {
        if (npc.distanceTo(hostile) < KEEP_AWAY + 2.0) {
            Vec3 away = npc.position().subtract(hostile.position()).normalize().scale(4.0);
            pathTo(npc.getX() + away.x, npc.getY(), npc.getZ() + away.z, CHASE_SPEED);
        }
    }

    private LivingEntity hurtAlly(ServerLevel level) {
        return hurtAlly(level, SUPPORT_HEAL_SHARE);
    }

    private LivingEntity hurtAlly(ServerLevel level, double below) {
        double range = orders.spec().range();
        LivingEntity worst = null;
        float worstShare = (float) below;
        Player leader = leader(level);
        AABB box = npc.getBoundingBox().inflate(range, 6.0, range);
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
            boolean ally = living == npc || living == leader || living.getTags().contains(CombatTags.ALLY)
                    || living instanceof TalkboxNpcEntity other && other.combat().side() == orders.side();
            if (!ally) {
                continue;
            }
            float share = living.getHealth() / Math.max(1.0F, living.getMaxHealth());
            if (share < worstShare) {
                worst = living;
                worstShare = share;
            }
        }
        return worst;
    }

    private void throwPotion(ServerLevel level, Entity at, ItemStack potion) {
        ThrownPotion thrown = new ThrownPotion(level, npc);
        thrown.setItem(potion);
        Vec3 delta = at.position().add(0, at.getBbHeight() * 0.5, 0).subtract(npc.getEyePosition());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        thrown.shoot(delta.x, delta.y + horizontal * 0.2, delta.z, (float) POTION_POWER, 8.0F);
        npc.playSound(SoundEvents.WITCH_THROW, 1.0F, 0.8F + npc.getRandom().nextFloat() * 0.4F);
        npc.swing(InteractionHand.MAIN_HAND);
        launch(level, thrown);
    }

    private void launch(ServerLevel level, Entity projectile) {
        if (level.addFreshEntity(projectile)) {
            shots.add(new Shot(projectile, level.getGameTime() + PROJECTILE_LIFE_TICKS));
        }
    }

    private void expireShots(ServerLevel level) {
        if (shots.isEmpty()) {
            return;
        }
        long now = level.getGameTime();
        Iterator<Shot> iterator = shots.iterator();
        while (iterator.hasNext()) {
            Shot shot = iterator.next();
            if (shot.projectile().isRemoved()) {
                iterator.remove();
            } else if (now >= shot.expires()) {
                shot.projectile().discard();
                iterator.remove();
            }
        }
    }

    public void discardShots() {
        for (Shot shot : shots) {
            if (!shot.projectile().isRemoved()) {
                shot.projectile().discard();
            }
        }
        shots.clear();
    }

    public String dragonPhase() {
        return dragonPhase;
    }
}
