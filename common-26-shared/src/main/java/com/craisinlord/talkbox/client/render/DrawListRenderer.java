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
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class DrawListRenderer {
    private static final float CONTIGUOUS_EPSILON = 0.01f;
    private static final int SPACE = ' ';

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

    public void render(TbGraphics graphics, DrawList list, float originX, float originY, float alpha) {
        if (list.isEmpty() || alpha <= 0f) {
            return;
        }
        resolveTables(list);
        Font font = Minecraft.getInstance().font;
        graphics.push();
        graphics.translate(originX, originY);
        drawQuads(graphics, list, alpha);
        drawGlyphs(graphics, list, font, alpha);
        drawIcons(graphics, list, alpha);
        graphics.pop();
    }

    public void submitWorld(DrawList list, PoseStack pose, SubmitNodeCollector collector, float alpha, int light, boolean seeThrough) {
        if (list.isEmpty() || alpha <= 0f) {
            return;
        }
        resolveTables(list);
        int quads = list.quadCount();
        for (int i = 0; i < quads; i++) {
            WorldFills.fill(collector, pose, list.quadLeft(i), list.quadTop(i), list.quadRight(i), list.quadBottom(i), 0f,
                    UiColors.fade(list.quadColor(i), alpha), light);
        }
        Font.DisplayMode mode = seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL;
        int count = list.glyphCount();
        int i = 0;
        while (i < count) {
            int color = UiColors.fade(list.glyphColor(i), alpha);
            if (!UiColors.visibleText(color)) {
                i++;
                continue;
            }
            Style style = styles.style(fontIds[list.glyphFont(i)], list.glyphFlags(i));
            int end = fillRun(list, i, count, style);
            float scale = list.glyphScale(i);
            pose.pushPose();
            pose.translate(list.glyphX(i), list.glyphY(i), 0f);
            if (scale != 1f) {
                pose.scale(scale, scale, 1f);
            }
            collector.submitText(pose, 0f, 0f, run.snapshot(), false, mode, light, color, UiColors.TRANSPARENT, UiColors.TRANSPARENT);
            pose.popPose();
            i = end;
        }
    }

    private void drawQuads(TbGraphics graphics, DrawList list, float alpha) {
        int count = list.quadCount();
        for (int i = 0; i < count; i++) {
            int color = UiColors.fade(list.quadColor(i), alpha);
            if (UiColors.alpha(color) > 0) {
                graphics.fill(list.quadLeft(i), list.quadTop(i), list.quadRight(i), list.quadBottom(i), color);
            }
        }
    }

    private void drawGlyphs(TbGraphics graphics, DrawList list, Font font, float alpha) {
        int count = list.glyphCount();
        int i = 0;
        while (i < count) {
            int color = UiColors.fade(list.glyphColor(i), alpha);
            if (!UiColors.visibleText(color)) {
                i++;
                continue;
            }
            Style style = styles.style(fontIds[list.glyphFont(i)], list.glyphFlags(i));
            int end = fillRun(list, i, count, style);
            graphics.text(font, run.snapshot(), list.glyphX(i), list.glyphY(i), list.glyphScale(i), color);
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

    private void drawIcons(TbGraphics graphics, DrawList list, float alpha) {
        int count = list.iconCount();
        for (int i = 0; i < count; i++) {
            if (!UiColors.visibleText(UiColors.fade(list.iconColor(i), alpha))) {
                continue;
            }
            graphics.item(itemStacks[list.iconItem(i)], list.iconX(i), list.iconY(i), list.iconSize(i));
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
