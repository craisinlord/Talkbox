package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    // hides every name tag in convos + cutscenes, armor stands use thier own renderer so they still show
    @Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void talkbox$hideName(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        if (TalkboxClient.ready() && TalkboxClient.state().controller().hidesNameplates()) {
            cir.setReturnValue(false);
        }
    }
}
