package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.Talkbox;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerEntity.class)
public abstract class ServerEntityMixin {
    @Shadow
    @Final
    private Entity entity;

    @Inject(method = "addPairing", at = @At("TAIL"))
    private void talkbox$startTracking(ServerPlayer player, CallbackInfo ci) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().entityTracked(player, entity);
        }
    }

    @Inject(method = "removePairing", at = @At("TAIL"))
    private void talkbox$stopTracking(ServerPlayer player, CallbackInfo ci) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().entityUntracked(player, entity);
        }
    }
}
