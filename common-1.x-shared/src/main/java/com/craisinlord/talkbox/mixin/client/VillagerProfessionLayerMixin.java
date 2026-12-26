package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.VillagerProfessionLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerProfessionLayer.class)
public abstract class VillagerProfessionLayerMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void talkbox$ownTexture(PoseStack pose, MultiBufferSource buffers, int light, LivingEntity entity, float swing, float swingAmount,
            float partialTick, float age, float headYaw, float headPitch, CallbackInfo ci) {
        if (!TalkboxClient.ready()) {
            return;
        }
        VillagerDress dress = TalkboxClient.state().disguises().dressOf(entity);
        if (dress != null && !dress.wearsClothes()) {
            ci.cancel();
        }
    }
}
