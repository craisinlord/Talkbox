package com.craisinlord.talkbox.client.render;

import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.GuiRenderPipelineVariant;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

public final class TbGraphics {
    private static final GuiPipeline GUI_TEXTURED = GuiPipeline.TEXTURED;
    private static final int UV_SUBDIVISIONS = 64;
    private static final float ITEM_PIXELS = 16f;
    private static final float QUARTER_TURN = (float) (Math.PI / 2.0);

    private final GuiGraphicsExtractor source;

    public TbGraphics(GuiGraphicsExtractor source) {
        this.source = source;
    }

    public GuiGraphicsExtractor source() {
        return source;
    }

    public int guiWidth() {
        return source.guiWidth();
    }

    public int guiHeight() {
        return source.guiHeight();
    }

    public void push() {
        source.pose().pushMatrix();
    }

    public void pop() {
        source.pose().popMatrix();
    }

    public void translate(float x, float y) {
        source.pose().translate(x, y);
    }

    public void scale(float x, float y) {
        source.pose().scale(x, y);
    }

    public void nextLayer() {
        source.nextStratum();
    }

    public void fill(int x0, int y0, int x1, int y1, int argb) {
        if (UiColors.alpha(argb) > 0) {
            source.fill(x0, y0, x1, y1, argb);
        }
    }

    public void fill(float x0, float y0, float x1, float y1, int argb) {
        if (x1 <= x0 || y1 <= y0 || UiColors.alpha(argb) == 0) {
            return;
        }
        Matrix3x2fStack pose = source.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.scale(x1 - x0, y1 - y0);
        source.fill(0, 0, 1, 1, argb);
        pose.popMatrix();
    }

    public void text(Font font, String text, int x, int y, int argb) {
        if (UiColors.visibleText(argb)) {
            source.text(font, text, x, y, argb, false);
        }
    }

    public void text(Font font, Component text, int x, int y, int argb) {
        if (UiColors.visibleText(argb)) {
            source.text(font, text, x, y, argb, false);
        }
    }

    public void text(Font font, FormattedCharSequence text, int x, int y, int argb) {
        if (UiColors.visibleText(argb)) {
            source.text(font, text, x, y, argb, false);
        }
    }

    public void text(Font font, FormattedCharSequence text, float x, float y, float scale, int argb) {
        if (!UiColors.visibleText(argb)) {
            return;
        }
        Matrix3x2fStack pose = source.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        if (scale != 1f) {
            pose.scale(scale, scale);
        }
        source.text(font, text, 0, 0, argb, false);
        pose.popMatrix();
    }

    public void texture(Identifier texture, int textureWidth, int textureHeight, float x0, float y0, float x1, float y1,
            float u0, float v0, float u1, float v1, int argb) {
        if (x1 <= x0 || y1 <= y0 || u1 == u0 || v1 <= v0 || UiColors.alpha(argb) == 0) {
            return;
        }
        int regionWidth = Math.max(1, Math.round(Math.abs(u1 - u0) * UV_SUBDIVISIONS));
        int regionHeight = Math.max(1, Math.round((v1 - v0) * UV_SUBDIVISIONS));
        Matrix3x2fStack pose = source.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.scale((x1 - x0) / regionWidth, (y1 - y0) / regionHeight);
        source.blit(GUI_TEXTURED, texture, 0, 0, u0 * UV_SUBDIVISIONS, v0 * UV_SUBDIVISIONS,
                regionWidth, regionHeight, u1 < u0 ? -regionWidth : regionWidth, regionHeight,
                textureWidth * UV_SUBDIVISIONS, textureHeight * UV_SUBDIVISIONS, argb);
        pose.popMatrix();
    }

    public void turnedTexture(Identifier texture, int textureWidth, int textureHeight, float x0, float y0, float x1, float y1,
            float u0, float v0, float u1, float v1, int argb) {
        Matrix3x2fStack pose = source.pose();
        pose.pushMatrix();
        pose.translate(x1, y0);
        pose.rotate(QUARTER_TURN);
        texture(texture, textureWidth, textureHeight, 0f, 0f, y1 - y0, x1 - x0, u0, v0, u1, v1, argb);
        pose.popMatrix();
    }

    public void sprite(Identifier sprite, int x, int y, int width, int height) {
        source.blitSprite(GUI_TEXTURED, sprite, x, y, width, height);
    }

    public void item(ItemStack stack, float x, float y, float size) {
        Matrix3x2fStack pose = source.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        float scale = size / ITEM_PIXELS;
        if (scale != 1f) {
            pose.scale(scale, scale);
        }
        source.item(stack, 0, 0);
        pose.popMatrix();
    }

    public void fakeItem(ItemStack stack, int x, int y) {
        source.fakeItem(stack, x, y);
    }

    public void item(ItemStack stack, int x, int y) {
        source.item(stack, x, y);
    }

    public void itemDecorations(Font font, ItemStack stack, int x, int y, String countText) {
        source.itemDecorations(font, stack, x, y, countText);
    }

    public void itemTooltip(Font font, ItemStack stack, int mouseX, int mouseY) {
        source.setTooltipForNextFrame(font, stack, mouseX, mouseY);
    }

    public void scissor(int x0, int y0, int x1, int y1) {
        source.enableScissor(x0, y0, x1, y1);
    }

    public void endScissor() {
        source.disableScissor();
    }

    public void tooltip(Font font, Component text, int mouseX, int mouseY) {
        source.setTooltipForNextFrame(font, text, mouseX, mouseY);
    }

    public void tooltip(Font font, List<FormattedCharSequence> lines, int x, int y) {
        source.setTooltipForNextFrame(font, lines, x, y);
    }
}
