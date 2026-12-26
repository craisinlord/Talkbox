package com.craisinlord.talkbox.neoforge.mixin;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(LivingEntity.class)
public abstract class RiderHitMixin {
    @Unique
    private static final int TALKBOX$HIT_EVERY = 10;

    @Shadow
    protected float lastHurt;

    @Unique
    private Int2LongOpenHashMap talkbox$riderHits;

    @WrapMethod(method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z")
    private boolean talkbox$ownRhythm(ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        LivingEntity self = (LivingEntity) (Object) this;
        Entity mount = source.getDirectEntity();
        if (mount == null || !WeaponEffects.npcRides(mount) || AbilityHooks.flightFor(mount).isEmpty()) {
            return original.call(level, source, amount);
        }
        long now = level.getGameTime();
        if (talkbox$riderHits != null && talkbox$riderHits.getOrDefault(mount.getId(), Long.MIN_VALUE) > now) {
            return false;
        }
        int protection = self.invulnerableTime;
        float strength = lastHurt;
        self.invulnerableTime = 0;
        boolean landed = original.call(level, source, amount);
        self.invulnerableTime = protection;
        lastHurt = strength;
        if (landed) {
            if (talkbox$riderHits == null) {
                talkbox$riderHits = new Int2LongOpenHashMap();
            }
            talkbox$riderHits.values().removeIf(until -> until <= now);
            talkbox$riderHits.put(mount.getId(), now + TALKBOX$HIT_EVERY);
        }
        return landed;
    }
}
