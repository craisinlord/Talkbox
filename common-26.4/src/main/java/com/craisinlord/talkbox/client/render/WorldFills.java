package com.craisinlord.talkbox.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;

public final class WorldFills {
    private WorldFills() {}

    public static void fill(SubmitNodeCollector collector, PoseStack pose, float left, float top, float right, float bottom, float z,
            int argb, int light) {
        if (right <= left || bottom <= top || UiColors.alpha(argb) == 0) {
            return;
        }
        pose.pushPose();
        pose.translate(0f, 0f, z);
        collector.submitTextBackground(pose, left, top, right, bottom, argb, Font.DisplayMode.NORMAL, light);
        pose.popPose();
    }
}
