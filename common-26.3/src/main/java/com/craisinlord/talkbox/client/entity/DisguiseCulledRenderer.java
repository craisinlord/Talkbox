package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;

abstract class DisguiseCulledRenderer<S extends EntityRenderState> extends EntityRenderer<TalkboxNpcEntity, S> {
    DisguiseCulledRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(TalkboxNpcEntity entity, Frustum frustum, double x, double y, double z, float partialTick) {
        if (super.shouldRender(entity, frustum, x, y, z, partialTick)) {
            return true;
        }
        NpcModels models = TalkboxClient.state().models();
        if (models.modelOf(entity) != null) {
            return entity.shouldRender(x, y, z) && frustum.isVisible(models.bounds(entity));
        }
        Entity disguise = TalkboxClient.state().disguises().dummyFor(entity);
        try {
            return disguise != null && entityRenderDispatcher.getRenderer(disguise).shouldRender(disguise, frustum, x, y, z, partialTick);
        } catch (RuntimeException e) {
            TalkboxClient.state().disguises().failed(disguise, e);
            return false;
        }
    }
}
