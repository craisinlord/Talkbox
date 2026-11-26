package com.craisinlord.talkbox.client.render;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.style.Panel;
import com.craisinlord.talkbox.core.style.PanelLayer;
import net.minecraft.client.gui.GuiGraphics;

public final class PanelRenderer {
    private final TexturedQuadBatch batch = new TexturedQuadBatch();

    public void draw(GuiGraphics graphics, Panel panel, float x, float y, float width, float height, int argb) {
        draw(graphics, panel, 0, panel.layers().size(), x, y, width, height, argb);
    }

    public void draw(GuiGraphics graphics, Panel panel, int from, int to, float x, float y, float width, float height, int argb) {
        if (width <= 0 || height <= 0 || UiColors.alpha(argb) == 0) {
            return;
        }
        for (PanelLayer layer : panel.layers().subList(from, to)) {
            int color = layer.tinted(argb);
            if (UiColors.alpha(color) == 0) {
                continue;
            }
            batch.begin(graphics, McIds.toMc(layer.texture()), layer.textureWidth(), TextureFrames.height(layer), color);
            layer.emit(x, y, width, height, batch::quad);
            batch.end();
        }
    }
}
