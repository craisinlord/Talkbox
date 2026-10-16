package com.craisinlord.talkbox.client.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public final class TexturedQuadBatch {
    private BufferBuilder builder;
    private Matrix4f matrix;
    private float invWidth;
    private float invHeight;
    private float[] shaderColor;

    public TexturedQuadBatch begin(GuiGraphics graphics, ResourceLocation texture, int textureWidth, int textureHeight,
            int argb) {
        graphics.flush();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        matrix = graphics.pose().last().pose();
        invWidth = 1f / textureWidth;
        invHeight = 1f / textureHeight;
        shaderColor = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderColor(shaderColor[0] * (argb >> 16 & 0xFF) / 255f, shaderColor[1] * (argb >> 8 & 0xFF) / 255f,
                shaderColor[2] * (argb & 0xFF) / 255f, shaderColor[3] * (argb >>> 24) / 255f);
        builder = Tesselator.getInstance().getBuilder();
        builder.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        return this;
    }

    public void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
        quad(x0, y0, x1, y1, u0, v0, u1, v1, false);
    }

    public void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, boolean turned) {
        if (x1 <= x0 || y1 <= y0) {
            return;
        }
        float a0 = u0 * invWidth;
        float a1 = u1 * invWidth;
        float b0 = v0 * invHeight;
        float b1 = v1 * invHeight;
        builder.vertex(matrix, x0, y0, 0f).uv(a0, turned ? b1 : b0).endVertex();
        builder.vertex(matrix, x0, y1, 0f).uv(turned ? a1 : a0, b1).endVertex();
        builder.vertex(matrix, x1, y1, 0f).uv(a1, turned ? b0 : b1).endVertex();
        builder.vertex(matrix, x1, y0, 0f).uv(turned ? a0 : a1, b0).endVertex();
    }

    public void end() {
        BufferBuilder.RenderedBuffer rendered = builder.endOrDiscardIfEmpty();
        if (rendered != null) {
            BufferUploader.drawWithShader(rendered);
        }
        RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
        builder = null;
        matrix = null;
        RenderSystem.disableBlend();
    }
}
