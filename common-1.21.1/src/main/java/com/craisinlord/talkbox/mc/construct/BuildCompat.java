package com.craisinlord.talkbox.mc.construct;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.entity.BlockEntity;

final class BuildCompat {
    private BuildCompat() {}

    static void load(ServerLevel level, BlockEntity entity, CompoundTag data) {
        entity.loadWithComponents(data, level.registryAccess());
    }

    static CompoundTag saved(ServerLevel level, BlockEntity entity) {
        return entity.saveWithoutMetadata(level.registryAccess());
    }

    static void settleIn(ServerLevel level, Mob mob) {
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.COMMAND, null);
        mob.setPersistenceRequired();
    }
}
