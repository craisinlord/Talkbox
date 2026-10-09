package com.craisinlord.talkbox.fabric.mixin;

import com.craisinlord.talkbox.mc.interact.WorldEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityHurtMixin {
    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"))
    private void talkbox$hurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        WorldEvents.entityDamaged((LivingEntity) (Object) this, source);
    }
}
