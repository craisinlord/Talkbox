package com.craisinlord.talkbox.forge.mixin;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import com.craisinlord.talkbox.mc.combat.AllyDamage;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class RiderHitMixin {
    @Unique
    private static final int TALKBOX$HIT_EVERY = 10;

    @Shadow
    protected float lastHurt;

    @Unique
    private Int2LongOpenHashMap talkbox$riderHits;

    @Unique
    private DamageSource talkbox$riderHit;

    @Unique
    private int talkbox$protection;

    @Unique
    private float talkbox$strength;

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), cancellable = true)
    private void talkbox$beginRiderHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        Entity mount = source.getDirectEntity();
        if (self.level().isClientSide || mount == null || !AllyDamage.npcRides(mount) || AbilityHooks.flightFor(mount).isEmpty()) {
            return;
        }
        if (talkbox$riderHits != null && talkbox$riderHits.getOrDefault(mount.getId(), Long.MIN_VALUE) > self.level().getGameTime()) {
            cir.setReturnValue(false);
            return;
        }
        talkbox$riderHit = source;
        talkbox$protection = self.invulnerableTime;
        talkbox$strength = lastHurt;
        self.invulnerableTime = 0;
    }

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("RETURN"))
    private void talkbox$endRiderHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (talkbox$riderHit == null || talkbox$riderHit != source) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        talkbox$riderHit = null;
        self.invulnerableTime = talkbox$protection;
        lastHurt = talkbox$strength;
        if (cir.getReturnValue()) {
            long now = self.level().getGameTime();
            if (talkbox$riderHits == null) {
                talkbox$riderHits = new Int2LongOpenHashMap();
            }
            talkbox$riderHits.values().removeIf(until -> until <= now);
            talkbox$riderHits.put(source.getDirectEntity().getId(), now + TALKBOX$HIT_EVERY);
        }
    }
}
