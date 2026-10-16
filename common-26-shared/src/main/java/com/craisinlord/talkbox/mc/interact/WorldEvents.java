package com.craisinlord.talkbox.mc.interact;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.mc.McIds;
import com.craisinlord.talkbox.mc.TalkboxRuntime;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;

public final class WorldEvents {
    private static final long MORNING_TICKS_PER_DAY = 24_000L;
    private static final long MORNING_END = 1_000L;
    private WorldEvents() {}

    public static void playerAttacked(Player attacker, Entity target) {
        if (!(attacker instanceof ServerPlayer player) || !(target instanceof LivingEntity) || !Talkbox.isInitialized()) {
            return;
        }
        hurt(player, target);
    }

    public static void entityDamaged(Entity target, DamageSource source) {
        if (target == null || source == null || target.level().isClientSide()) {
            return;
        }
        Entity attacker = source.getEntity();
        if (attacker instanceof ServerPlayer player && source.getDirectEntity() != attacker) {
            hurt(player, target);
        }
    }

    public static void projectileHit(Projectile projectile, Entity target) {
        if (projectile == null || target == null || target.level().isClientSide()) {
            return;
        }
        if (projectile.getOwner() instanceof ServerPlayer player && target != player) {
            hurt(player, target);
        }
    }

    private static void hurt(ServerPlayer player, Entity target) {
        if (!Talkbox.isInitialized()) {
            return;
        }
        TalkboxRuntime runtime = Talkbox.runtime();
        runtime.bindings().handle(target).ifPresent(handle -> runtime.npcHurt(player, handle));
    }

    public static void itemTossed(Player thrower, ItemStack stack) {
        if (!(thrower instanceof ServerPlayer player) || stack == null || stack.isEmpty() || !Talkbox.isInitialized()) {
            return;
        }
        Talkbox.runtime().itemDropped(player, itemId(stack), itemTags(stack));
    }

    public static TbId itemId(ItemStack stack) {
        return McIds.fromLocation(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public static Set<TbId> itemTags(ItemStack stack) {
        return stack.typeHolder().tags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
    }

    public static void entityDied(LivingEntity entity, DamageSource source) {
        if (entity == null || entity.level().isClientSide() || !Talkbox.isInitialized()) {
            return;
        }
        if (entity instanceof ServerPlayer player) {
            playerDied(player, source);
        } else {
            Talkbox.runtime().npcDying(entity, source);
        }
    }

    public static void playerDied(ServerPlayer player, DamageSource source) {
        TbId damageType = null;
        Set<TbId> damageTags = Set.of();
        TbId killerType = null;
        Set<TbId> killerTags = Set.of();
        if (source != null) {
            damageType = source.typeHolder().unwrapKey().map(key -> McIds.fromLocation(key.identifier())).orElse(null);
            damageTags = source.typeHolder().tags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
            Entity killer = source.getEntity();
            if (killer != null && killer != player) {
                killerType = McIds.fromLocation(BuiltInRegistries.ENTITY_TYPE.getKey(killer.getType()));
                killerTags = killer.getType().builtInRegistryHolder().tags().map(tag -> McIds.fromLocation(tag.location())).collect(Collectors.toSet());
            }
        }
        Talkbox.runtime().playerDied(player, damageType, damageTags, killerType, killerTags);
    }

    public static float vitality(Player player) {
        return player.getHealth() + player.getAbsorptionAmount();
    }

    public static void playerDamaged(Player player, float vitalityBefore) {
        if (player instanceof ServerPlayer serverPlayer && vitality(player) < vitalityBefore && Talkbox.isInitialized()) {
            Talkbox.runtime().playerDamaged(serverPlayer);
        }
    }

    public static void playerRespawned(Player player) {
        if (player instanceof ServerPlayer serverPlayer && Talkbox.isInitialized()) {
            Talkbox.runtime().playerRespawned(serverPlayer);
        }
    }

    public static void playerSlept(ServerPlayer player, boolean started) {
        if (player == null || !Talkbox.isInitialized()) {
            return;
        }
        boolean morning = !started && player.level().getOverworldClockTime() % MORNING_TICKS_PER_DAY < MORNING_END;
        Talkbox.runtime().playerSlept(player, started, morning);
    }

    public static void advancementEarned(Player earner, AdvancementHolder advancement) {
        if (earner instanceof ServerPlayer player && advancement != null && Talkbox.isInitialized()) {
            Talkbox.runtime().storyEvent(player, McIds.fromLocation(advancement.id()));
        }
    }
}
