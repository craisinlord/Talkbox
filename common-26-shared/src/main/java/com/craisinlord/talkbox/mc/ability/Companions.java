package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.combat.CombatTags;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class Companions {
    static final double SEARCH = 32.0;

    private Companions() {}

    static Entity spawn(ServerLevel level, TbId type, String nbt, Vec3 at, float yaw, LivingEntity owner, String role) {
        EntityType<?> entityType = BuiltInRegistries.ENTITY_TYPE.getOptional(McIds.toLocation(type)).orElse(null);
        if (entityType == null) {
            return null;
        }
        Entity entity = entityType.create(level, EntitySpawnReason.EVENT);
        if (entity == null) {
            return null;
        }
        entity.snapTo(at.x, at.y, at.z, yaw, 0.0F);
        if (entity instanceof Mob mob) {
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), EntitySpawnReason.EVENT, null);
        }
        if (nbt != null) {
            try {
                TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
                entity.saveWithoutId(output);
                CompoundTag data = output.buildResult();
                data.merge(TagParser.parseCompoundFully(nbt));
                UUID id = entity.getUUID();
                entity.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), data));
                entity.setUUID(id);
                entity.snapTo(at.x, at.y, at.z, yaw, 0.0F);
            } catch (CommandSyntaxException | RuntimeException e) {
                Talkbox.LOGGER.warn("Talkbox could not apply the nbt of {}: {}", type, e.getMessage());
            }
        }
        entity.addTag(role);
        entity.addTag(AbilityTags.owner(owner.getUUID()));
        if (temporary(owner)) {
            entity.addTag(AbilityTags.TEMPORARY);
        }
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        return level.addFreshEntity(entity) ? entity : null;
    }

    static boolean temporary(LivingEntity owner) {
        return owner.entityTags().contains(CombatTags.STAND_IN) || owner.entityTags().contains(CombatTags.ACTOR)
                || owner.entityTags().contains(CombatTags.BATTLE);
    }

    static boolean ownedBy(Entity entity, LivingEntity owner, String role) {
        return entity != null && entity.entityTags().contains(role) && entity.entityTags().contains(AbilityTags.owner(owner.getUUID()));
    }

    static Entity find(LivingEntity owner, String role) {
        if (!(owner.level() instanceof ServerLevel level)) {
            return null;
        }
        AABB box = owner.getBoundingBox().inflate(SEARCH);
        List<Entity> found = level.getEntities(owner, box, entity -> entity.isAlive() && ownedBy(entity, owner, role));
        return found.isEmpty() ? null : found.get(0);
    }

    static boolean duplicate(Entity entity) {
        boolean pet = entity.entityTags().contains(AbilityTags.PET);
        if (!pet && !entity.entityTags().contains(AbilityTags.MOUNT) || !(entity.level() instanceof ServerLevel here)) {
            return false;
        }
        UUID id = ownerOf(entity);
        if (id == null) {
            return false;
        }
        for (ServerLevel level : here.getServer().getAllLevels()) {
            if (level.getEntity(id) instanceof TalkboxNpcEntity owner && owner.isAlive()) {
                Entity current = pet ? owner.companion().pet().orElse(null) : owner.getVehicle();
                return current != null && current != entity && ownedBy(current, owner, pet ? AbilityTags.PET : AbilityTags.MOUNT);
            }
        }
        return false;
    }

    private static UUID ownerOf(Entity entity) {
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(AbilityTags.OWNER_PREFIX)) {
                try {
                    return UUID.fromString(tag.substring(AbilityTags.OWNER_PREFIX.length()));
                } catch (IllegalArgumentException e) {
                    return null;
                }
            }
        }
        return null;
    }

    static boolean orphan(Entity entity) {
        if (!entity.entityTags().contains(AbilityTags.TEMPORARY) || !(entity.level() instanceof ServerLevel level)) {
            return false;
        }
        for (String tag : entity.entityTags()) {
            if (tag.startsWith(AbilityTags.OWNER_PREFIX)) {
                try {
                    Entity owner = level.getEntity(UUID.fromString(tag.substring(AbilityTags.OWNER_PREFIX.length())));
                    return owner == null || !owner.isAlive();
                } catch (IllegalArgumentException e) {
                    return true;
                }
            }
        }
        return false;
    }
}
