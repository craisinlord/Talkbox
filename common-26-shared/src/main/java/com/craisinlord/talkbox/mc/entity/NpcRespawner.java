package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.respawn.RespawnRequest;
import com.craisinlord.talkbox.core.respawn.RespawnResult;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;

public final class NpcRespawner {
    private static final String LIFE_PREFIX = "talkbox.life.";
    private static final int MAX_SNAPSHOT_BYTES = 262_144;
    private static final int MAX_STEPS_UP = 3;
    private static final String ID = "id";
    private static final List<String> DROPPED_KEYS = List.of("Health", "DeathTime", "HurtTime", "HurtByTimestamp", "Fire", "HasVisualFire",
            "Motion", "FallDistance", "fall_distance", "Passengers", "Leash", "leash", "ActiveEffects", "active_effects", "TicksFrozen", "Air",
            "PortalCooldown", "SleepingX", "SleepingY", "SleepingZ", "sleeping_pos", "FallFlying",
            "last_hurt_by_mob", "ticks_since_last_hurt_by_mob", "last_hurt_by_player", "last_hurt_by_player_memory_time");

    private NpcRespawner() {}

    public static int life(Entity entity) {
        int life = 0;
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(LIFE_PREFIX)) {
                try {
                    life = Math.max(life, Integer.parseInt(tag.substring(LIFE_PREFIX.length())));
                } catch (NumberFormatException e) {
                    continue;
                }
            }
        }
        return life;
    }

    public static void setLife(Entity entity, int life) {
        for (String tag : new ArrayList<>(entity.entityTags())) {
            if (tag.startsWith(LIFE_PREFIX)) {
                entity.removeTag(tag);
            }
        }
        entity.addTag(LIFE_PREFIX + life);
    }

    public static String snapshot(Entity entity, TbLog log) {
        try {
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.registryAccess());
            entity.saveWithoutId(output);
            CompoundTag tag = output.buildResult();
            tag.putString(ID, EntityType.getKey(entity.getType()).toString());
            DROPPED_KEYS.forEach(tag::remove);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            NbtIo.writeCompressed(tag, out);
            if (out.size() > MAX_SNAPSHOT_BYTES) {
                log.warn("Talkbox cannot respawn " + entity.getStringUUID() + ": its saved data is too large");
                return null;
            }
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (IOException | RuntimeException e) {
            log.error("Talkbox could not save " + entity.getStringUUID() + " for its respawn", e);
            return null;
        }
    }

    public static RespawnResult respawn(TalkboxRuntime runtime, MinecraftServer server, RespawnRequest request) {
        ServerLevel level = request.dimension() == null ? server.overworld() : server.getLevel(McIds.key(Registries.DIMENSION, request.dimension()));
        if (level == null) {
            return RespawnResult.NOT_LOADED;
        }
        BlockPos pos = BlockPos.containing(request.pos().x(), request.pos().y(), request.pos().z());
        if (!Level.isInSpawnableBounds(pos) || level.isOutsideBuildHeight(pos)) {
            return RespawnResult.BLOCKED;
        }
        if (!level.areEntitiesLoaded(ChunkPos.pack(pos)) || !level.isPositionEntityTicking(pos)) {
            return RespawnResult.NOT_LOADED;
        }
        UUID id = UUID.fromString(request.entity());
        for (ServerLevel each : server.getAllLevels()) {
            Entity existing = each.getEntity(id);
            if (existing != null) {
                return existing.isAlive() ? RespawnResult.EXISTS : RespawnResult.BUSY;
            }
        }
        Entity entity;
        try {
            entity = build(level, request.snapshot());
        } catch (IOException | RuntimeException e) {
            runtime.log().error("Talkbox could not rebuild " + request.npc() + " (" + request.entity() + ")", e);
            return RespawnResult.INVALID;
        }
        if (!(entity instanceof LivingEntity living)) {
            runtime.log().warn("Talkbox could not rebuild " + request.npc() + " (" + request.entity() + "): unknown entity type");
            return RespawnResult.INVALID;
        }
        living.setUUID(id);
        if (living instanceof TalkboxNpcEntity npc) {
            npc.combat().disengage();
        }
        living.setHealth(living.getMaxHealth());
        living.setAirSupply(living.getMaxAirSupply());
        runtime.bindings().set(living, request.npc());
        setLife(living, request.life());
        if (!place(level, living, request)) {
            return RespawnResult.BLOCKED;
        }
        return level.tryAddFreshEntityWithPassengers(living) ? RespawnResult.SPAWNED : RespawnResult.BUSY;
    }

    private static Entity build(ServerLevel level, String snapshot) throws IOException {
        CompoundTag tag;
        try (ByteArrayInputStream in = new ByteArrayInputStream(Base64.getDecoder().decode(snapshot))) {
            tag = NbtIo.readCompressed(in, NbtAccounter.unlimitedHeap());
        }
        ValueInput input = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag);
        Entity entity = EntityType.by(input).map(type -> (Entity) type.create(level, EntitySpawnReason.LOAD)).orElse(null);
        if (entity == null) {
            return null;
        }
        entity.load(input);
        return entity;
    }

    private static boolean place(ServerLevel level, LivingEntity entity, RespawnRequest request) {
        for (int up = 0; up <= MAX_STEPS_UP; up++) {
            double y = request.pos().y() + up;
            entity.snapTo(request.pos().x(), y, request.pos().z(), entity.getYRot(), entity.getXRot());
            BlockPos feet = BlockPos.containing(request.pos().x(), y, request.pos().z());
            if (level.noCollision(entity) && !level.getFluidState(feet).is(FluidTags.LAVA)) {
                return true;
            }
        }
        return false;
    }
}
