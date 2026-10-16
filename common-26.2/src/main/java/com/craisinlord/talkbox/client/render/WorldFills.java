package com.craisinlord.talkbox.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

public final class WorldFills {
    private WorldFills() {}

    public static void fill(SubmitNodeCollector collector, PoseStack pose, float left, float top, float right, float bottom, float z,
            int argb, int light) {
        if (right <= left || bottom <= top || UiColors.alpha(argb) == 0) {
            return;
        }
        collector.submitCustomGeometry(pose, RenderTypes.textBackground(), (last, consumer) -> {
            consumer.addVertex(last, left, top, z).setColor(argb).setLight(light);
            consumer.addVertex(last, left, bottom, z).setColor(argb).setLight(light);
            consumer.addVertex(last, right, bottom, z).setColor(argb).setLight(light);
            consumer.addVertex(last, right, top, z).setColor(argb).setLight(light);
        });
    }
}
