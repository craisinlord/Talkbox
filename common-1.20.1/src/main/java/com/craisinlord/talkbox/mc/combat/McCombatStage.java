package com.craisinlord.talkbox.mc.combat;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.combat.AllyState;
import com.craisinlord.talkbox.core.combat.BattleArea;
import com.craisinlord.talkbox.core.combat.BossView;
import com.craisinlord.talkbox.core.combat.CombatOrders;
import com.craisinlord.talkbox.core.combat.CombatStage;
import com.craisinlord.talkbox.core.combat.EntityFilter;
import com.craisinlord.talkbox.core.combat.TargetRules;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.ability.AbilityStage;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.interact.WandActions;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class McCombatStage implements CombatStage {
    public static final String EFFECT_PORTAL = "portal";
    private static final UUID BOSS_SCALE = UUID.nameUUIDFromBytes("talkbox:battle_boss_scale".getBytes(StandardCharsets.UTF_8));
    private static final String BOSS_SCALE_NAME = "talkbox.battle_boss_scale";
    private static final int GROUND_SEARCH_UP = 4;
    private static final int GROUND_SEARCH_DOWN = 12;
    private static final int PORTAL_PARTICLES = 40;
    private static final double WAYSTONE_SEARCH = 48.0;
    private static final int SEAT_SEARCH = 1;
    private static final double BLOCK_CENTER = 0.5;
    private static final double SLAB_TOP = 0.5;
    private static final double SEAT_LOWEST = 0.25;
    private static final double SEAT_HIGHEST = 0.75;

    private final McServerPlatform platform;

    public McCombatStage(McServerPlatform platform) {
        this.platform = platform;
    }

    @Override
    public boolean supported() {
        return true;
    }

    @Override
    public void engage(NpcHandle npc, CombatOrders orders) {
        fighter(npc).ifPresent(entity -> entity.combat().engage(orders));
    }

    @Override
    public void disengage(NpcHandle npc) {
        fighter(npc).ifPresent(entity -> entity.combat().disengage());
    }

    @Override
    public boolean isEngaged(NpcHandle npc) {
        return fighter(npc).map(entity -> entity.combat().engaged()).orElse(false);
    }

    @Override
    public boolean isFighting(NpcHandle npc) {
        return fighter(npc).map(entity -> entity.combat().fighting() || entity.combat().downed()).orElse(false);
    }

    @Override
    public AllyState state(String entityId) {
        Entity entity = anyEntity(entityId);
        if (entity == null) {
            return AllyState.MISSING;
        }
        if (entity.isRemoved() || entity instanceof LivingEntity living && living.isDeadOrDying()) {
            return AllyState.DEAD;
        }
        if (entity instanceof TalkboxNpcEntity npc) {
            return npc.combat().state();
        }
        return AllyState.ALIVE;
    }

    @Override
    public boolean revive(String entityId) {
        return anyEntity(entityId) instanceof TalkboxNpcEntity npc && npc.isAlive() && npc.combat().revive();
    }

    @Override
    public boolean travel(NpcHandle npc, TbId dimension, Vec3 pos) {
        Optional<Entity> found = platform.findEntity(npc);
        ServerLevel target = level(dimension);
        if (found.isEmpty() || target == null) {
            return false;
        }
        Entity entity = found.get();
        CombatOrders orders = entity instanceof TalkboxNpcEntity fighter ? fighter.combat().orders() : null;
        if (entity.level() == target) {
            if (!AbilityStage.teleport(entity, pos.x(), pos.y(), pos.z())) {
                entity.teleportTo(pos.x(), pos.y(), pos.z());
            }
            return true;
        }
        net.minecraft.world.phys.Vec3 destination = ground(target, EntityType.PLAYER, new net.minecraft.world.phys.Vec3(pos.x(), pos.y(), pos.z()));
        entity.unRide();
        Entity moved = entity.getType().create(target);
        if (moved == null) {
            return false;
        }
        moved.restoreFrom(entity);
        moved.moveTo(destination.x, destination.y, destination.z, entity.getYRot(), entity.getXRot());
        moved.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        entity.remove(Entity.RemovalReason.CHANGED_DIMENSION);
        target.addDuringTeleport(moved);
        if (orders != null && moved instanceof TalkboxNpcEntity arrived) {
            arrived.combat().engage(orders);
        }
        return true;
    }

    @Override
    public Optional<String> spawnNpc(TbId npc, Spawn spawn) {
        ServerLevel level = level(spawn.dimension());
        if (level == null) {
            return Optional.empty();
        }
        EntityType<TalkboxNpcEntity> type = TalkboxObjects.npcEntityType();
        TalkboxNpcEntity entity = type.create(level);
        if (entity == null) {
            return Optional.empty();
        }
        net.minecraft.world.phys.Vec3 at = ground(level, type, gate(level, vec(spawn.pos()), spawn.arrival()));
        entity.moveTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        entity.setYHeadRot(entity.getYRot());
        tag(entity, spawn);
        entity.addTag(CombatTags.STAND_IN);
        if (!level.tryAddFreshEntityWithPassengers(entity)) {
            return Optional.empty();
        }
        WandActions.bind(platform.runtime(), entity, npc);
        if (spawn.orders() != null) {
            entity.combat().engage(spawn.orders());
        }
        arrive(level, at, spawn.arrival());
        return Optional.of(entity.getStringUUID());
    }

    @Override
    public Optional<String> spawnActor(TbId npc, TbId dimension, Vec3 pos, float yaw, boolean seat) {
        ServerLevel level = level(dimension);
        if (level == null) {
            return Optional.empty();
        }
        EntityType<TalkboxNpcEntity> type = TalkboxObjects.npcEntityType();
        TalkboxNpcEntity entity = type.create(level);
        if (entity == null) {
            return Optional.empty();
        }
        net.minecraft.world.phys.Vec3 at = seat ? seat(level, type, vec(pos)) : ground(level, type, vec(pos));
        entity.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        entity.addTag(CombatTags.ACTOR);
        if (!level.tryAddFreshEntityWithPassengers(entity)) {
            return Optional.empty();
        }
        WandActions.bind(platform.runtime(), entity, npc);
        return Optional.of(entity.getStringUUID());
    }

    @Override
    public Optional<String> spawnEntity(TbId typeId, Spawn spawn) {
        ServerLevel level = level(spawn.dimension());
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(McIds.toLocation(typeId)).orElse(null);
        if (level == null || type == null) {
            return Optional.empty();
        }
        Entity entity = type.create(level);
        if (entity == null) {
            return Optional.empty();
        }
        net.minecraft.world.phys.Vec3 at = ground(level, type, gate(level, vec(spawn.pos()), spawn.arrival()));
        entity.moveTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360.0F, 0.0F);
        tag(entity, spawn);
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), MobSpawnType.EVENT, null, null);
            mob.setPersistenceRequired();
        }
        if (!level.tryAddFreshEntityWithPassengers(entity)) {
            return Optional.empty();
        }
        if (spawn.aggroAt() != null && entity instanceof Mob mob) {
            ServerPlayer player = platform.server().getPlayerList().getPlayer(spawn.aggroAt());
            if (player != null && player.level() == level && !player.isCreative() && !player.isSpectator()) {
                mob.setTarget(player);
            }
        }
        arrive(level, at, spawn.arrival());
        return Optional.of(entity.getStringUUID());
    }

    private static void tag(Entity entity, Spawn spawn) {
        entity.addTag(CombatTags.BATTLE);
        entity.addTag(spawn.tag());
        entity.addTag(spawn.enemy() ? CombatTags.ENEMY : CombatTags.ALLY);
    }

    @Override
    public void remove(String entityId, String effect) {
        Entity entity = anyEntity(entityId);
        if (entity == null || entity.isRemoved()) {
            return;
        }
        if (entity.level() instanceof ServerLevel level) {
            arrive(level, entity.position(), effect);
        }
        if (entity instanceof TalkboxNpcEntity npc) {
            npc.combat().disengage();
        }
        entity.discard();
    }

    @Override
    public int removeTagged(String tag) {
        return removeTagged(Set.of(tag));
    }

    @Override
    public int removeTagged(Set<String> tags) {
        List<Entity> found = new ArrayList<>();
        for (ServerLevel level : platform.server().getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (!Collections.disjoint(tags, entity.getTags())) {
                    found.add(entity);
                }
            }
        }
        for (Entity entity : found) {
            entity.discard();
        }
        return found.size();
    }

    @Override
    public void setAway(NpcHandle npc, boolean away) {
        platform.findEntity(npc).ifPresent(entity -> {
            if (away) {
                entity.addTag(CombatTags.AWAY);
                entity.setInvisible(true);
                if (entity instanceof Mob mob) {
                    mob.getNavigation().stop();
                    mob.setNoAi(true);
                }
                if (entity instanceof TalkboxNpcEntity rider) {
                    rider.riding().remove();
                    rider.companion().remove();
                }
            } else if (entity.removeTag(CombatTags.AWAY)) {
                entity.setInvisible(false);
                if (entity instanceof Mob mob) {
                    mob.setNoAi(false);
                }
            }
        });
    }

    @Override
    public boolean isAway(NpcHandle npc) {
        return platform.findEntity(npc).map(entity -> entity.getTags().contains(CombatTags.AWAY)).orElse(false);
    }

    @Override
    public BossView boss(BattleArea area, EntityFilter filter) {
        ServerLevel level = level(area.dimension());
        if (level == null) {
            return BossView.MISSING;
        }
        List<LivingEntity> bosses = bosses(level, filter, area);
        if (bosses.isEmpty()) {
            return BossView.MISSING;
        }
        LivingEntity boss = bosses.get(0);
        String phase = boss instanceof EnderDragon dragon ? DragonPhases.name(dragon) : null;
        return new BossView(true, boss.isAlive(), phase, boss.getHealth(), boss.getStringUUID());
    }

    @Override
    public boolean scaleBoss(BattleArea area, EntityFilter filter, double multiplier) {
        ServerLevel level = level(area.dimension());
        if (level == null || multiplier <= 1.0) {
            return false;
        }
        boolean scaled = false;
        for (LivingEntity boss : bosses(level, filter, area)) {
            AttributeInstance health = boss.getAttribute(Attributes.MAX_HEALTH);
            if (health == null) {
                continue;
            }
            health.removeModifier(BOSS_SCALE);
            health.addPermanentModifier(new AttributeModifier(BOSS_SCALE, BOSS_SCALE_NAME, multiplier - 1.0, AttributeModifier.Operation.MULTIPLY_TOTAL));
            boss.setHealth(boss.getMaxHealth());
            scaled = true;
        }
        return scaled;
    }

    private List<LivingEntity> bosses(ServerLevel level, EntityFilter filter, BattleArea area) {
        List<LivingEntity> found = new ArrayList<>();
        for (EnderDragon dragon : level.getDragons()) {
            if (matches(dragon, filter)) {
                found.add(dragon);
            }
        }
        if (!found.isEmpty() || onlyDragon(filter)) {
            return found;
        }
        Set<Entity> seen = new LinkedHashSet<>();
        for (String known : area.known()) {
            Entity entity = entity(level, known);
            if (entity instanceof LivingEntity && !(entity instanceof EnderDragon) && matches(entity, filter)) {
                seen.add(entity);
            }
        }
        if (seen.isEmpty()) {
            for (Vec3 center : area.centers()) {
                AABB box = new AABB(center.x(), center.y(), center.z(), center.x(), center.y(), center.z()).inflate(area.radius());
                seen.addAll(level.getEntities((Entity) null, box, entity -> entity instanceof LivingEntity && !(entity instanceof EnderDragon)
                        && matches(entity, filter)));
            }
        }
        for (Entity entity : seen) {
            found.add((LivingEntity) entity);
        }
        return found;
    }

    private static Entity entity(ServerLevel level, String id) {
        try {
            return level.getEntity(UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public boolean insideStructure(UUID playerId, String structure) {
        ServerPlayer player = platform.server().getPlayerList().getPlayer(playerId);
        return player != null && BattlePlaces.insidePiece(player.serverLevel(), player.blockPosition(), structure);
    }

    private static boolean onlyDragon(EntityFilter filter) {
        return filter.tags().isEmpty() && filter.ids().size() == 1 && filter.ids().contains(TargetRules.ENDER_DRAGON);
    }

    private static boolean matches(Entity entity, EntityFilter filter) {
        TbId type = McIds.fromLocation(EntityType.getKey(entity.getType()));
        return filter.matches(type, tag -> entity.getType().is(TagKey.create(Registries.ENTITY_TYPE, McIds.toLocation(tag))));
    }

    @Override
    public boolean playerAlive(UUID player) {
        ServerPlayer online = platform.server().getPlayerList().getPlayer(player);
        return online == null || online.isAlive();
    }

    @Override
    public void arrivalEffect(TbId dimension, Vec3 pos, String style) {
        ServerLevel level = level(dimension);
        if (level != null) {
            arrive(level, vec(pos), style);
        }
    }

    @Override
    public Optional<Vec3> waystoneNear(TbId dimension, Vec3 pos, double radius) {
        ServerLevel level = level(dimension);
        if (level == null) {
            return Optional.empty();
        }
        return AbilityStage.waystoneNear(level, vec(pos), radius).map(stone -> new Vec3(stone.x, stone.y, stone.z));
    }

    private static net.minecraft.world.phys.Vec3 gate(ServerLevel level, net.minecraft.world.phys.Vec3 at, String style) {
        if (!AbilityStage.EFFECT_WAYSTONE.equals(style)) {
            return at;
        }
        return AbilityStage.waystoneNear(level, at, WAYSTONE_SEARCH).map(stone -> {
            double angle = level.getRandom().nextDouble() * Math.PI * 2;
            return stone.add(Math.cos(angle) * 1.5, 0, Math.sin(angle) * 1.5);
        }).orElse(at);
    }

    private static void arrive(ServerLevel level, net.minecraft.world.phys.Vec3 at, String style) {
        if (AbilityStage.effect(level, at, style)) {
            return;
        }
        if (!EFFECT_PORTAL.equals(style)) {
            return;
        }
        level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0, at.z, PORTAL_PARTICLES, 0.4, 0.8, 0.4, 0.4);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    private Optional<TalkboxNpcEntity> fighter(NpcHandle npc) {
        return platform.findEntity(npc).filter(TalkboxNpcEntity.class::isInstance).map(TalkboxNpcEntity.class::cast);
    }

    private Entity anyEntity(String entityId) {
        UUID id;
        try {
            id = UUID.fromString(entityId);
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
        for (ServerLevel level : platform.server().getAllLevels()) {
            Entity entity = level.getEntity(id);
            if (entity != null) {
                return entity;
            }
        }
        return null;
    }

    private ServerLevel level(TbId dimension) {
        if (dimension == null) {
            return platform.server().overworld();
        }
        return platform.server().getLevel(McIds.key(Registries.DIMENSION, dimension));
    }

    private static net.minecraft.world.phys.Vec3 vec(Vec3 pos) {
        return new net.minecraft.world.phys.Vec3(pos.x(), pos.y(), pos.z());
    }

    private static net.minecraft.world.phys.Vec3 ground(ServerLevel level, EntityType<?> type, net.minecraft.world.phys.Vec3 at) {
        int baseY = (int) Math.floor(at.y);
        for (int step = 0; step <= GROUND_SEARCH_DOWN; step++) {
            if (standable(level, type, at.x, baseY - step, at.z)) {
                return new net.minecraft.world.phys.Vec3(at.x, baseY - step, at.z);
            }
            if (step > 0 && step <= GROUND_SEARCH_UP && standable(level, type, at.x, baseY + step, at.z)) {
                return new net.minecraft.world.phys.Vec3(at.x, baseY + step, at.z);
            }
        }
        return at;
    }

    private static net.minecraft.world.phys.Vec3 seat(ServerLevel level, EntityType<?> type, net.minecraft.world.phys.Vec3 at) {
        BlockPos origin = BlockPos.containing(at);
        net.minecraft.world.phys.Vec3 best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int dy = 0; dy >= -SEAT_SEARCH; dy--) {
            for (int dx = -SEAT_SEARCH; dx <= SEAT_SEARCH; dx++) {
                for (int dz = -SEAT_SEARCH; dz <= SEAT_SEARCH; dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    OptionalDouble surface = seatSurface(level, pos);
                    if (surface.isEmpty()) {
                        continue;
                    }
                    net.minecraft.world.phys.Vec3 spot = new net.minecraft.world.phys.Vec3(pos.getX() + BLOCK_CENTER, pos.getY() + surface.getAsDouble(),
                            pos.getZ() + BLOCK_CENTER);
                    double distance = spot.distanceToSqr(at);
                    if (distance < bestDistance) {
                        best = spot;
                        bestDistance = distance;
                    }
                }
            }
        }
        return best == null ? ground(level, type, at) : best;
    }

    private static OptionalDouble seatSurface(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof StairBlock) {
            return state.getValue(StairBlock.HALF) == Half.BOTTOM ? OptionalDouble.of(SLAB_TOP) : OptionalDouble.empty();
        }
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return OptionalDouble.empty();
        }
        VoxelShape shape = state.getShape(level, pos);
        if (shape.isEmpty()) {
            return OptionalDouble.empty();
        }
        double top = shape.max(Direction.Axis.Y);
        return top >= SEAT_LOWEST && top <= SEAT_HIGHEST ? OptionalDouble.of(top) : OptionalDouble.empty();
    }

    private static boolean standable(ServerLevel level, EntityType<?> type, double x, int y, double z) {
        BlockPos below = BlockPos.containing(x, y - 1, z);
        if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            return false;
        }
        AABB box = type.getDimensions().makeBoundingBox(x, y, z);
        return level.noCollision(box) && !level.containsAnyLiquid(box);
    }
}
