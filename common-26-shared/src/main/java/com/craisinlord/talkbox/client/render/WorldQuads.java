package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.Panel;
import com.craisinlord.talkbox.core.style.PanelLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public final class WorldQuads {
    private static final float LAYER_SPREAD = 0.5f;

    private WorldQuads() {}

    public static void panel(SubmitNodeCollector collector, PoseStack pose, Panel panel, float x, float y, float width,
            float height, float z, int argb, int light) {
        List<PanelLayer> layers = panel.layers();
        for (int i = 0; i < layers.size(); i++) {
            PanelLayer layer = layers.get(i);
            int color = layer.tinted(argb);
            if (UiColors.alpha(color) == 0) {
                continue;
            }
            float layerZ = z * (1f - LAYER_SPREAD * i / layers.size());
            float invW = 1f / layer.textureWidth();
            float invH = 1f / TextureFrames.height(layer);
            collector.order(i + 1 - layers.size()).submitCustomGeometry(pose, RenderTypes.text(McIds.toMc(layer.texture())), (last, consumer) ->
                    layer.emit(x, y, width, height, (x0, y0, x1, y1, u0, v0, u1, v1, turned) -> {
                        consumer.addVertex(last, x0, y0, layerZ).setColor(color).setUv(u0 * invW, (turned ? v1 : v0) * invH).setLight(light);
                        consumer.addVertex(last, x0, y1, layerZ).setColor(color).setUv((turned ? u1 : u0) * invW, v1 * invH).setLight(light);
                        consumer.addVertex(last, x1, y1, layerZ).setColor(color).setUv(u1 * invW, (turned ? v0 : v1) * invH).setLight(light);
                        consumer.addVertex(last, x1, y0, layerZ).setColor(color).setUv((turned ? u0 : u1) * invW, v0 * invH).setLight(light);
                    }));
        }
    }

    public static void picture(SubmitNodeCollector collector, PoseStack pose, TbId texture, float left, float top, float width, float height,
            float v0, float v1, int argb, int light) {
        if (UiColors.alpha(argb) == 0) {
            return;
        }
        float right = left + width;
        float bottom = top + height;
        collector.submitCustomGeometry(pose, RenderTypes.text(McIds.toMc(texture)), (last, consumer) -> {
            consumer.addVertex(last, left, top, 0f).setColor(argb).setUv(0f, v0).setLight(light);
            consumer.addVertex(last, left, bottom, 0f).setColor(argb).setUv(0f, v1).setLight(light);
            consumer.addVertex(last, right, bottom, 0f).setColor(argb).setUv(1f, v1).setLight(light);
            consumer.addVertex(last, right, top, 0f).setColor(argb).setUv(1f, v0).setLight(light);
        });
    }
}
