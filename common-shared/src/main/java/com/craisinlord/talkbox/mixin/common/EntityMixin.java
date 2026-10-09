package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.Talkbox;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideNpc(ServerPlayer player, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof LivingEntity living && Talkbox.isInitialized() && Talkbox.runtime().hidesNpc(player, living)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "setRemoved", at = @At("HEAD"))
    private void talkbox$npcRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (reason.shouldDestroy() && (Object) this instanceof LivingEntity living && Talkbox.isInitialized()) {
            Talkbox.runtime().entityRemoved(living);
        }
    }
}
