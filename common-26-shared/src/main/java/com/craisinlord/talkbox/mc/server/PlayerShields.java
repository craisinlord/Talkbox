package com.craisinlord.talkbox.mc.server;

import com.craisinlord.talkbox.mc.combat.CombatTags;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;

public final class PlayerShields {
    public static final int GRACE_TICKS = 40;
    private static final int CALM_EVERY_TICKS = 10;
    private static final double CALM_RANGE = 64;
    private static final Map<UUID, Shield> SHIELDS = new ConcurrentHashMap<>();

    private static final class Shield {
        private final Set<Mob> fighters = new LinkedHashSet<>();
        private volatile int until = Integer.MAX_VALUE;
    }

    private PlayerShields() {}

    public static boolean covers(LivingEntity entity) {
        return !SHIELDS.isEmpty() && entity instanceof ServerPlayer && SHIELDS.containsKey(entity.getUUID());
    }

    public static boolean blocks(LivingEntity entity, DamageSource source) {
        return covers(entity) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY);
    }

    static void raise(ServerPlayer player) {
        SHIELDS.computeIfAbsent(player.getUUID(), id -> new Shield()).until = Integer.MAX_VALUE;
        calm(player, SHIELDS.get(player.getUUID()));
    }

    static void lower(MinecraftServer server, UUID player) {
        Shield shield = SHIELDS.get(player);
        if (shield != null) {
            shield.until = server.getTickCount() + GRACE_TICKS;
        }
    }

    static void forget(UUID player) {
        SHIELDS.remove(player);
    }

    static void clear() {
        SHIELDS.clear();
    }

    static void tick(McServerPlatform platform) {
        if (SHIELDS.isEmpty()) {
            return;
        }
        int now = platform.server().getTickCount();
        for (Map.Entry<UUID, Shield> entry : SHIELDS.entrySet()) {
            ServerPlayer player = platform.player(entry.getKey());
            Shield shield = entry.getValue();
            if (player == null) {
                SHIELDS.remove(entry.getKey());
            } else if (now >= shield.until) {
                SHIELDS.remove(entry.getKey());
                resume(player, shield);
            } else if (now % CALM_EVERY_TICKS == 0) {
                calm(player, shield);
            }
        }
    }

    private static void calm(ServerPlayer player, Shield shield) {
        for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(CALM_RANGE), mob -> mob.getTarget() == player)) {
            mob.setTarget(null);
            if (mob.getBrain().hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) {
                mob.getBrain().eraseMemory(MemoryModuleType.ATTACK_TARGET);
            }
            mob.getNavigation().stop();
            if (mob.entityTags().contains(CombatTags.ENEMY)) {
                shield.fighters.add(mob);
            }
        }
    }

    private static void resume(ServerPlayer player, Shield shield) {
        for (Mob mob : shield.fighters) {
            if (mob.isAlive() && mob.getTarget() == null && mob.level() == player.level() && player.isAlive()
                    && !player.isCreative() && !player.isSpectator()) {
                mob.setTarget(player);
            }
        }
    }
}
