package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.ThemeAnimations;
import com.craisinlord.talkbox.core.style.Panel;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.ContinueIndicator;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class ThemeRenderer {
    public static final int INDICATOR_SIZE = ContinueIndicator.SIZE;
    public static final int NAME_PLATE_HEIGHT = 16;
    public static final int NAME_PLATE_TEXT_PADDING = 3;

    private final PanelRenderer panels = new PanelRenderer();

    public void box(GuiGraphics graphics, ThemeDefinition theme, float x, float y, float width, float height,
            float alpha) {
        panel(graphics, theme.box(), x, y, width, height, theme.boxOpacity() * alpha);
    }

    public void decoration(GuiGraphics graphics, ThemeDefinition theme, float x, float y, float width, float height, float alpha) {
        if (theme.decoration().shown(width)) {
            panel(graphics, theme.decoration().picture(), x, y, width, height, theme.boxOpacity() * alpha);
        }
    }

    public void boxBehind(GuiGraphics graphics, ThemeDefinition theme, float x, float y, float width, float height, float alpha) {
        Panel box = theme.box();
        panels.draw(graphics, box, 0, box.layersBehind(), x, y, width, height, UiColors.fade(UiColors.WHITE, theme.boxOpacity() * alpha));
    }

    public void boxInFront(GuiGraphics graphics, ThemeDefinition theme, float x, float y, float width, float height, float alpha) {
        Panel box = theme.box();
        panels.draw(graphics, box, box.layersBehind(), box.layers().size(), x, y, width, height,
                UiColors.fade(UiColors.WHITE, theme.boxOpacity() * alpha));
    }

    public void panel(GuiGraphics graphics, Panel panel, float x, float y, float width, float height, float alpha) {
        panels.draw(graphics, panel, x, y, width, height, UiColors.fade(UiColors.WHITE, alpha));
    }

    public int namePlateWidth(ThemeDefinition theme, Font font, String name) {
        return font.width(name) + theme.namePlate().slices().horizontal() + NAME_PLATE_TEXT_PADDING * 2;
    }

    public void namePlate(GuiGraphics graphics, ThemeDefinition theme, Font font, String name, int color, int x, int y,
            float alpha) {
        int width = namePlateWidth(theme, font, name);
        panel(graphics, theme.namePlate(), x, y, width, NAME_PLATE_HEIGHT, theme.boxOpacity() * alpha);
        int textColor = UiColors.fade(color, alpha);
        if (UiColors.visibleText(textColor)) {
            int textX = x + theme.namePlate().slices().left() + NAME_PLATE_TEXT_PADDING;
            int textY = y + (NAME_PLATE_HEIGHT - font.lineHeight) / 2 + 1;
            graphics.drawString(font, name, textX, textY, textColor, false);
        }
    }

    public void continueIndicator(GuiGraphics graphics, ThemeDefinition theme, float x, float y, long timeMs,
            AccessibilitySettings accessibility, float alpha) {
        ContinueIndicator indicator = theme.continueIndicator();
        if (!ThemeAnimations.indicatorVisible(indicator, timeMs, accessibility)) {
            return;
        }
        float top = y - ThemeAnimations.indicatorOffsetY(indicator, timeMs, accessibility);
        panel(graphics, indicator.picture(), x, top, INDICATOR_SIZE, INDICATOR_SIZE, alpha);
    }
}
