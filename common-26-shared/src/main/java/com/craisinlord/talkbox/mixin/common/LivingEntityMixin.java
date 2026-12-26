package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.mc.entity.NpcDamage;
import com.craisinlord.talkbox.mc.entity.NpcDeaths;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    @ModifyVariable(method = "hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), argsOnly = true)
    private float talkbox$scaleDamage(float amount, ServerLevel level, DamageSource source, float original) {
        return NpcDamage.scale((LivingEntity) (Object) this, source, amount);
    }

    @Inject(method = "checkTotemDeathProtection", at = @At("HEAD"), cancellable = true)
    private void talkbox$keepAlive(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (NpcDamage.keepAlive((LivingEntity) (Object) this, source)) {
            cir.setReturnValue(true);
        }
    }

    @WrapOperation(method = "dropAllDeathLoot", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;dropEquipment(Lnet/minecraft/server/level/ServerLevel;)V"), require = 0)
    private void talkbox$keepEquipment(LivingEntity self, ServerLevel at, Operation<Void> original, ServerLevel level, DamageSource source) {
        if (!NpcDeaths.keepsEquipment(self, source)) {
            original.call(self, at);
        }
    }
}
