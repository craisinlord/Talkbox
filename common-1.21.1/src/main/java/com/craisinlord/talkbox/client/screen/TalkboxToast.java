package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.toast.ToastPages;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class TalkboxToast implements Toast {
    private static final ResourceLocation BACKGROUND = ResourceLocation.withDefaultNamespace("toast/advancement");
    private static final int ICON_X = 8;
    private static final int ICON_Y = 8;
    private static final int TEXT_X_WITH_ICON = 30;
    private static final int TEXT_X_PLAIN = 8;
    private static final int TITLE_Y = 7;
    private static final int SUBTITLE_Y = 18;

    private final Component title;
    private final List<Page> pages;

    public record Page(Component subtitle, ItemStack icon) {}

    public TalkboxToast(Component title, List<Page> pages) {
        this.title = title;
        this.pages = List.copyOf(pages);
    }

    @Override
    public Visibility render(GuiGraphics graphics, ToastComponent component, long timeSinceVisible) {
        graphics.blitSprite(BACKGROUND, 0, 0, width(), height());
        Font font = component.getMinecraft().font;
        Page page = pages.get(ToastPages.pageAt(timeSinceVisible, pages.size(), component.getNotificationDisplayTimeMultiplier()));
        int textX = TEXT_X_PLAIN;
        if (!page.icon().isEmpty()) {
            graphics.renderFakeItem(page.icon(), ICON_X, ICON_Y);
            textX = TEXT_X_WITH_ICON;
        }
        int maxWidth = width() - textX - TEXT_X_PLAIN;
        graphics.drawString(font, font.substrByWidth(title, maxWidth).getString(), textX, TITLE_Y, UiColors.TOAST_TITLE,
                false);
        if (page.subtitle() != null) {
            graphics.drawString(font, font.substrByWidth(page.subtitle(), maxWidth).getString(), textX, SUBTITLE_Y,
                    UiColors.TOAST_SUBTITLE, false);
        }
        return timeSinceVisible >= ToastPages.displayMs(pages.size()) * component.getNotificationDisplayTimeMultiplier()
                ? Visibility.HIDE
                : Visibility.SHOW;
    }
}
