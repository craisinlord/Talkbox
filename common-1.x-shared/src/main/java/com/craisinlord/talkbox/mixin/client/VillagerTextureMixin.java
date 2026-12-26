package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntityRenderer.class)
public abstract class VillagerTextureMixin {
    @ModifyVariable(method = "getRenderType", at = @At("STORE"), ordinal = 0)
    private ResourceLocation talkbox$villagerTexture(ResourceLocation texture, LivingEntity entity) {
        if (!(entity instanceof VillagerDataHolder) || !TalkboxClient.ready()) {
            return texture;
        }
        VillagerDress dress = TalkboxClient.state().disguises().dressOf(entity);
        ResourceLocation own = dress == null || dress.texture() == null ? null : McIds.toMc(dress.texture());
        if (own == null || Minecraft.getInstance().getTextureManager().getTexture(own) == MissingTextureAtlasSprite.getTexture()) {
            return texture;
        }
        return own;
    }
}
