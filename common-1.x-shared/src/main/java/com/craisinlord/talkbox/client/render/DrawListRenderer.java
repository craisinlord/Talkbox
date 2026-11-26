package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.GlyphFlags;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Matrix4f;

public final class DrawListRenderer {
    private static final float CONTIGUOUS_EPSILON = 0.01f;
    private static final int SPACE = ' ';
    private static final float ITEM_PIXELS = 16f;

    private final FontStyles styles;
    private final GlyphMetrics metrics;
    private final GlyphRun run = new GlyphRun();
    private final Map<TbId, ItemStack> stacks = new HashMap<>();
    private TbId[] fontIds = new TbId[4];
    private ItemStack[] itemStacks = new ItemStack[4];

    public DrawListRenderer(FontStyles styles, GlyphMetrics metrics) {
        this.styles = styles;
        this.metrics = metrics;
    }

    public void render(GuiGraphics graphics, DrawList list, float originX, float originY, float alpha) {
        if (list.isEmpty() || alpha <= 0f) {
            return;
        }
        resolveTables(list);
        Font font = Minecraft.getInstance().font;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(originX, originY, 0f);
        MultiBufferSource.BufferSource buffers = graphics.bufferSource();
        drawQuads(list, pose.last().pose(), buffers, alpha);
        drawGlyphs(list, font, pose, buffers, alpha, Font.DisplayMode.NORMAL, LightTexture.FULL_BRIGHT);
        graphics.flush();
        drawIcons(graphics, list, alpha);
        pose.popPose();
    }

    public void renderWorld(DrawList list, PoseStack pose, MultiBufferSource buffers, float alpha, int light, boolean seeThrough) {
        if (list.isEmpty() || alpha <= 0f) {
            return;
        }
        resolveTables(list);
        Font font = Minecraft.getInstance().font;
        Matrix4f matrix = pose.last().pose();
        int count = list.quadCount();
        for (int i = 0; i < count; i++) {
            WorldQuads.fill(matrix, buffers, list.quadLeft(i), list.quadTop(i), list.quadRight(i), list.quadBottom(i), 0f,
                    UiColors.fade(list.quadColor(i), alpha), light);
        }
        drawGlyphs(list, font, pose, buffers, alpha, seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, light);
    }

    private void drawQuads(DrawList list, Matrix4f matrix, MultiBufferSource buffers, float alpha) {
        int count = list.quadCount();
        for (int i = 0; i < count; i++) {
            int color = UiColors.fade(list.quadColor(i), alpha);
            if (UiColors.alpha(color) > 0) {
                GuiQuads.fill(buffers, matrix, list.quadLeft(i), list.quadTop(i), list.quadRight(i), list.quadBottom(i),
                        color);
            }
        }
    }

    private void drawGlyphs(DrawList list, Font font, PoseStack pose, MultiBufferSource buffers, float alpha, Font.DisplayMode mode,
            int light) {
        int count = list.glyphCount();
        int i = 0;
        while (i < count) {
            int color = UiColors.fade(list.glyphColor(i), alpha);
            if (!UiColors.visibleText(color)) {
                i++;
                continue;
            }
            float scale = list.glyphScale(i);
            Style style = styles.style(fontIds[list.glyphFont(i)], list.glyphFlags(i));
            int end = fillRun(list, i, count, style);
            float x = list.glyphX(i);
            float y = list.glyphY(i);
            if (scale == 1f) {
                font.drawInBatch(run, x, y, color, false, pose.last().pose(), buffers, mode, 0, light);
            } else {
                pose.pushPose();
                pose.translate(x, y, 0f);
                pose.scale(scale, scale, 1f);
                font.drawInBatch(run, 0f, 0f, color, false, pose.last().pose(), buffers, mode, 0, light);
                pose.popPose();
            }
            i = end;
        }
    }

    private int fillRun(DrawList list, int start, int count, Style style) {
        int color = list.glyphColor(start);
        int font = list.glyphFont(start);
        int flags = list.glyphFlags(start);
        float scale = list.glyphScale(start);
        float y = list.glyphY(start);
        float space = Float.NaN;
        run.begin(style).add(list.glyphCodePoint(start));
        int end = start + 1;
        while (end < count
                && list.glyphColor(end) == color
                && list.glyphFont(end) == font
                && list.glyphFlags(end) == flags
                && list.glyphScale(end) == scale
                && list.glyphY(end) == y) {
            float gap = list.glyphX(end) - list.glyphX(end - 1) - list.glyphAdvance(end - 1);
            if (Math.abs(gap) >= CONTIGUOUS_EPSILON) {
                if (Float.isNaN(space)) {
                    space = metrics.advance(SPACE, fontIds[font], GlyphFlags.has(flags, GlyphFlags.BOLD)) * scale;
                }
                if (Math.abs(gap - space) >= CONTIGUOUS_EPSILON) {
                    break;
                }
                run.add(SPACE);
            }
            run.add(list.glyphCodePoint(end));
            end++;
        }
        return end;
    }

    private void drawIcons(GuiGraphics graphics, DrawList list, float alpha) {
        int count = list.iconCount();
        PoseStack pose = graphics.pose();
        for (int i = 0; i < count; i++) {
            if (!UiColors.visibleText(UiColors.fade(list.iconColor(i), alpha))) {
                continue;
            }
            ItemStack stack = itemStacks[list.iconItem(i)];
            float scale = list.iconSize(i) / ITEM_PIXELS;
            pose.pushPose();
            pose.translate(list.iconX(i), list.iconY(i), 0f);
            pose.scale(scale, scale, 1f);
            graphics.renderItem(stack, 0, 0);
            pose.popPose();
        }
    }

    private void resolveTables(DrawList list) {
        int fonts = list.fontCount();
        if (fontIds.length < fonts) {
            fontIds = new TbId[Math.max(fonts, fontIds.length * 2)];
        }
        for (int i = 0; i < fonts; i++) {
            fontIds[i] = list.font(i);
        }
        int items = list.itemCount();
        if (itemStacks.length < items) {
            itemStacks = new ItemStack[Math.max(items, itemStacks.length * 2)];
        }
        for (int i = 0; i < items; i++) {
            itemStacks[i] = stacks.computeIfAbsent(list.item(i), DrawListRenderer::stackFor);
        }
    }

    private static ItemStack stackFor(TbId id) {
        return BuiltInRegistries.ITEM.getOptional(McIds.toMc(id)).map(ItemStack::new)
                .orElseGet(() -> new ItemStack(Items.BARRIER));
    }
}
