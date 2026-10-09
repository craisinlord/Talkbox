package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.input.ControllerSupport;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.client.input.ControllerControls;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public final class ControllerHintBar {
    public static final String SEPARATOR = "   ";
    public static final int MARGIN = 6;
    public static final int PADDING = 3;

    private ControllerHintBar() {}

    public static boolean visible() {
        return ControllerSupport.active();
    }

    public static void render(GuiGraphics graphics, Font font, ControlContext context, int screenWidth, int screenHeight) {
        if (!visible()) {
            return;
        }
        MutableComponent line = Component.empty();
        boolean first = true;
        for (ControllerControls.Hint hint : ControllerControls.hints(context)) {
            if (!first) {
                line.append(Component.literal(SEPARATOR));
            }
            first = false;
            for (ControllerAction action : hint.actions()) {
                line.append(ControllerSupport.get().glyph(action));
            }
            line.append(Component.literal(" ")).append(Labels.of(hint.label()));
        }
        if (first) {
            return;
        }
        int width = font.width(line);
        int x = (screenWidth - width) / 2;
        int y = screenHeight - MARGIN - font.lineHeight;
        graphics.fill(x - PADDING, y - PADDING, x + width + PADDING, y + font.lineHeight + PADDING, UiColors.SUBTITLE_BACKGROUND);
        graphics.drawString(font, line, x, y, UiColors.SCREEN_TEXT, false);
    }
}
