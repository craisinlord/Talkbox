package com.craisinlord.talkbox.compat.geckolib;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoObjectRenderer;

final class GeckoNpcRenderer extends GeoObjectRenderer<GeckoNpc> {
    private static final float LIFT = 0.01f;

    GeckoNpcRenderer(GeckoNpcModel model) {
        super(model);
        withScale(model.definition.scale());
        addRenderLayer(new GeckoNpcItems(this));
    }

    void draw(GeckoNpc npc, PoseStack pose, MultiBufferSource buffers, float partialTick, int light) {
        animatable = npc;
        defaultRender(pose, npc, buffers, null, null, 0f, partialTick, light);
    }

    @Override
    public long getInstanceId(GeckoNpc npc) {
        return npc.npc.getId();
    }

    @Override
    public int getPackedOverlay(GeckoNpc npc, float u, float partialTick) {
        return OverlayTexture.pack(OverlayTexture.u(u), OverlayTexture.v(npc.npc.hurtTime > 0 || npc.npc.deathTime > 0));
    }

    @Override
    public void preRender(PoseStack pose, GeckoNpc npc, BakedGeoModel model, MultiBufferSource buffers, VertexConsumer buffer,
            boolean isReRender, float partialTick, int light, int overlay, float red, float green, float blue, float alpha) {
        objectRenderTranslations = new Matrix4f(pose.last().pose());
        scaleModelForRender(scaleWidth, scaleHeight, pose, npc, model, isReRender, partialTick, light, overlay);
        pose.translate(0f, LIFT, 0f);
    }

    @Override
    public void renderRecursively(PoseStack pose, GeckoNpc npc, GeoBone bone, RenderType type, MultiBufferSource buffers,
            VertexConsumer buffer, boolean isReRender, float partialTick, int light, int overlay, float red, float green, float blue, float alpha) {
        if (!bone.getName().equals(npc.model.definition.head())) {
            super.renderRecursively(pose, npc, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, red, green, blue, alpha);
            return;
        }
        float pitch = bone.getRotX();
        float yaw = bone.getRotY();
        bone.setRotX(pitch + npc.headPitch);
        bone.setRotY(yaw + npc.headYaw);
        super.renderRecursively(pose, npc, bone, type, buffers, buffer, isReRender, partialTick, light, overlay, red, green, blue, alpha);
        bone.setRotX(pitch);
        bone.setRotY(yaw);
        bone.resetStateChanges();
    }
}
