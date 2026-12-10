package com.craisinlord.talkbox.fabric.mixin;

import com.craisinlord.talkbox.fabric.TargetVetoes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
public abstract class MobTargetMixin {
    @Inject(method = "setTarget", at = @At("HEAD"), cancellable = true)
    private void talkbox$vetoTarget(LivingEntity target, CallbackInfo ci) {
        if (TargetVetoes.vetoes((Mob) (Object) this, target)) {
            ci.cancel();
        }
    }
}
