package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.Panel;
import com.craisinlord.talkbox.core.style.PanelLayer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

public final class WorldQuads {
    private static final float LAYER_SPREAD = 0.5f;

    private WorldQuads() {}

    public static void panel(Matrix4f matrix, MultiBufferSource buffers, Panel panel, float x, float y, float width,
            float height, float z, int argb, int light) {
        List<PanelLayer> layers = panel.layers();
        for (int i = 0; i < layers.size(); i++) {
            PanelLayer layer = layers.get(i);
            int color = layer.tinted(argb);
            if (UiColors.alpha(color) == 0) {
                continue;
            }
            float layerZ = z * (1f - LAYER_SPREAD * i / layers.size());
            VertexConsumer consumer = buffers.getBuffer(RenderType.text(McIds.toMc(layer.texture())));
            float invW = 1f / layer.textureWidth();
            float invH = 1f / TextureFrames.height(layer);
            layer.emit(x, y, width, height, (x0, y0, x1, y1, u0, v0, u1, v1, turned) -> {
                consumer.addVertex(matrix, x0, y0, layerZ).setColor(color).setUv(u0 * invW, (turned ? v1 : v0) * invH).setLight(light);
                consumer.addVertex(matrix, x0, y1, layerZ).setColor(color).setUv((turned ? u1 : u0) * invW, v1 * invH).setLight(light);
                consumer.addVertex(matrix, x1, y1, layerZ).setColor(color).setUv(u1 * invW, (turned ? v0 : v1) * invH).setLight(light);
                consumer.addVertex(matrix, x1, y0, layerZ).setColor(color).setUv((turned ? u0 : u1) * invW, v0 * invH).setLight(light);
            });
        }
    }

    public static void picture(Matrix4f matrix, MultiBufferSource buffers, TbId texture, float left, float top, float width, float height,
            float v0, float v1, int argb, int light) {
        if (UiColors.alpha(argb) == 0) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.text(McIds.toMc(texture)));
        float right = left + width;
        float bottom = top + height;
        consumer.addVertex(matrix, left, top, 0f).setColor(argb).setUv(0f, v0).setLight(light);
        consumer.addVertex(matrix, left, bottom, 0f).setColor(argb).setUv(0f, v1).setLight(light);
        consumer.addVertex(matrix, right, bottom, 0f).setColor(argb).setUv(1f, v1).setLight(light);
        consumer.addVertex(matrix, right, top, 0f).setColor(argb).setUv(1f, v0).setLight(light);
    }

    public static void fill(Matrix4f matrix, MultiBufferSource buffers, float left, float top, float right, float bottom, float z,
            int argb, int light) {
        fill(matrix, buffers, RenderType.textBackground(), left, top, right, bottom, z, argb, light);
    }

    public static void fillSeeThrough(Matrix4f matrix, MultiBufferSource buffers, float left, float top, float right, float bottom,
            float z, int argb, int light) {
        fill(matrix, buffers, RenderType.textBackgroundSeeThrough(), left, top, right, bottom, z, argb, light);
    }

    private static void fill(Matrix4f matrix, MultiBufferSource buffers, RenderType type, float left, float top, float right,
            float bottom, float z, int argb, int light) {
        if (right <= left || bottom <= top || UiColors.alpha(argb) == 0) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(type);
        consumer.addVertex(matrix, left, top, z).setColor(argb).setLight(light);
        consumer.addVertex(matrix, left, bottom, z).setColor(argb).setLight(light);
        consumer.addVertex(matrix, right, bottom, z).setColor(argb).setLight(light);
        consumer.addVertex(matrix, right, top, z).setColor(argb).setLight(light);
    }
}
