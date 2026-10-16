package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.mc.entity.NpcDeaths;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobMixin {
    @Inject(method = "dropCustomDeathLoot", at = @At("HEAD"), cancellable = true)
    private void talkbox$keepEquipment(ServerLevel level, DamageSource source, boolean recentlyHit, CallbackInfo ci) {
        if (NpcDeaths.keepsEquipment((Mob) (Object) this, source)) {
            ci.cancel();
        }
    }
}
