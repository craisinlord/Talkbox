package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.mc.interact.WorldEvents;
import com.craisinlord.talkbox.mc.server.PlayerShields;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {
    @Unique
    private float talkbox$vitality;

    @Inject(method = "canBeSeenAsEnemy", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideDuringCutscene(CallbackInfoReturnable<Boolean> cir) {
        if (PlayerShields.covers((Player) (Object) this)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V", at = @At("HEAD"))
    private void talkbox$beforeDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo ci) {
        talkbox$vitality = WorldEvents.vitality((Player) (Object) this);
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V", at = @At("RETURN"))
    private void talkbox$afterDamage(ServerLevel level, DamageSource source, float amount, CallbackInfo ci) {
        WorldEvents.playerDamaged((Player) (Object) this, talkbox$vitality);
    }
}
