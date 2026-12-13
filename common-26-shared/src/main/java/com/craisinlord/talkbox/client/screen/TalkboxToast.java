package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.toast.ToastPages;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class TalkboxToast implements Toast {
    private static final Identifier BACKGROUND = Identifier.withDefaultNamespace("toast/advancement");
    private static final int ICON_X = 8;
    private static final int ICON_Y = 8;
    private static final int TEXT_X_WITH_ICON = 30;
    private static final int TEXT_X_PLAIN = 8;
    private static final int TITLE_Y = 7;
    private static final int SUBTITLE_Y = 18;

    private final Component title;
    private final List<Page> pages;
    private Visibility visibility = Visibility.SHOW;
    private double displayTimeMultiplier = 1.0;

    public record Page(Component subtitle, ItemStack icon) {}

    public TalkboxToast(Component title, List<Page> pages) {
        this.title = title;
        this.pages = List.copyOf(pages);
    }

    @Override
    public Visibility getWantedVisibility() {
        return visibility;
    }

    @Override
    public void update(ToastManager manager, long timeSinceVisible) {
        displayTimeMultiplier = manager.getNotificationDisplayTimeMultiplier();
        visibility = timeSinceVisible >= ToastPages.displayMs(pages.size()) * displayTimeMultiplier
                ? Visibility.HIDE
                : Visibility.SHOW;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source, Font font, long timeSinceVisible) {
        TbGraphics graphics = new TbGraphics(source);
        graphics.sprite(BACKGROUND, 0, 0, width(), height());
        Page page = pages.get(ToastPages.pageAt(timeSinceVisible, pages.size(), displayTimeMultiplier));
        int textX = TEXT_X_PLAIN;
        if (!page.icon().isEmpty()) {
            graphics.fakeItem(page.icon(), ICON_X, ICON_Y);
            textX = TEXT_X_WITH_ICON;
        }
        int maxWidth = width() - textX - TEXT_X_PLAIN;
        graphics.text(font, font.plainSubstrByWidth(title.getString(), maxWidth), textX, TITLE_Y, UiColors.TOAST_TITLE);
        if (page.subtitle() != null) {
            graphics.text(font, font.plainSubstrByWidth(page.subtitle().getString(), maxWidth), textX, SUBTITLE_Y,
                    UiColors.TOAST_SUBTITLE);
        }
    }
}
