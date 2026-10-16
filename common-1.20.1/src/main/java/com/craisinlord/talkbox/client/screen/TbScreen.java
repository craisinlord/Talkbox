package com.craisinlord.talkbox.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public abstract class TbScreen extends Screen {
    protected TbScreen(Component title) {
        super(title);
    }

    protected void drawBackdrop(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
    }

    protected boolean scrolled(double mouseX, double mouseY, double delta) {
        return false;
    }

    protected static void tickBox(MultiLineEditBox box) {
        box.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackdrop(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        return scrolled(mouseX, mouseY, delta) || super.mouseScrolled(mouseX, mouseY, delta);
    }
}
