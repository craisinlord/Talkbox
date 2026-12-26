package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.entity.VillagerPiecesLayer;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;
import net.minecraft.world.entity.npc.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(VillagerRenderer.class)
public abstract class VillagerRendererMixin extends MobRenderer<Villager, VillagerModel<Villager>> {
    private VillagerRendererMixin(EntityRendererProvider.Context context, VillagerModel<Villager> model, float shadow) {
        super(context, model, shadow);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void talkbox$addPieces(EntityRendererProvider.Context context, CallbackInfo ci) {
        addLayer(new VillagerPiecesLayer<>(this));
    }
}
