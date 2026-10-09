package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.UiColors;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class TalkboxButton {
    public static final int HEIGHT = 14;
    public static final int PADDING = 6;

    private int x;
    private int y;
    private int width;
    private boolean enabled = true;
    private boolean visible = true;

    public void place(int left, int top, int buttonWidth) {
        x = left;
        y = top;
        width = buttonWidth;
    }

    public static int widthFor(Font font, Component label) {
        return font.width(label) + PADDING * 2;
    }

    public void setEnabled(boolean value) {
        enabled = value;
    }

    public void setVisible(boolean value) {
        visible = value;
    }

    public boolean enabled() {
        return enabled && visible;
    }

    public int width() {
        return width;
    }

    public void render(GuiGraphics graphics, Font font, Component label, int mouseX, int mouseY, float alpha) {
        if (!visible) {
            return;
        }
        boolean hovered = enabled && contains(mouseX, mouseY);
        int fill = !enabled ? UiColors.BUTTON_DISABLED : hovered ? UiColors.BUTTON_HOVER : UiColors.BUTTON_FILL;
        graphics.fill(x, y, x + width, y + HEIGHT, UiColors.fade(fill, alpha));
        int text = UiColors.fade(enabled ? UiColors.BUTTON_TEXT : UiColors.BUTTON_TEXT_DISABLED, alpha);
        if (UiColors.visibleText(text)) {
            graphics.drawString(font, label, x + (width - font.width(label)) / 2, y + (HEIGHT - font.lineHeight) / 2 + 1, text, false);
        }
    }

    public boolean contains(double mouseX, double mouseY) {
        return visible && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + HEIGHT;
    }

    public boolean clicked(double mouseX, double mouseY) {
        return enabled() && contains(mouseX, mouseY);
    }
}
