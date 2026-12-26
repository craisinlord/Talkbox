package com.craisinlord.talkbox.mixin.common;

import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class MountAllyMixin {
    @Inject(method = "isAlliedTo(Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), cancellable = true)
    private void talkbox$riderAllies(Entity other, CallbackInfoReturnable<Boolean> cir) {
        if (WeaponEffects.riderSpares((Entity) (Object) this, other)) {
            cir.setReturnValue(true);
        }
    }
}
