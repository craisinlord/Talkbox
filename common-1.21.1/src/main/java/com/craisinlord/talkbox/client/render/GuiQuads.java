package com.craisinlord.talkbox.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

public final class GuiQuads {
    private GuiQuads() {}

    public static void fill(MultiBufferSource buffers, Matrix4f matrix, float left, float top, float right, float bottom,
            int argb) {
        if (right <= left || bottom <= top) {
            return;
        }
        VertexConsumer consumer = buffers.getBuffer(RenderType.gui());
        consumer.addVertex(matrix, left, top, 0f).setColor(argb);
        consumer.addVertex(matrix, left, bottom, 0f).setColor(argb);
        consumer.addVertex(matrix, right, bottom, 0f).setColor(argb);
        consumer.addVertex(matrix, right, top, 0f).setColor(argb);
    }
}
