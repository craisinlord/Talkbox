package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.conversation.HandInView;
import com.craisinlord.talkbox.core.present.layout.PanelAnchor;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HandInPanel {
    public static final int ICON = 16;
    public static final int GAP = 4;
    public static final long TAG_CYCLE_MS = 1000L;
    private static final String REQUEST_KEY = "talkbox.hand_in.request";
    private static final String REQUEST_FALLBACK = "%s × %s";
    private static final String HAVE_KEY = "talkbox.hand_in.have";
    private static final String HAVE_FALLBACK = "You have %s";
    private static final String TAG_PREFIX = "#";
    private static final Component OFFER = Component.translatableWithFallback("talkbox.hand_in.offer", "Offer");
    private static final Component CANCEL = Component.translatableWithFallback("talkbox.hand_in.cancel", "Cancel");
    private static final Component HINT = Component.translatableWithFallback("talkbox.hand_in.hint", "Enter: offer, Esc: cancel");

    private final TalkboxButton offer = new TalkboxButton();
    private final TalkboxButton cancel = new TalkboxButton();
    private HandInView cachedView;
    private List<ItemStack> options = List.of();
    private int x;
    private int y;
    private int width;
    private int height;
    private int held;

    public void layout(Font font, ThemeDefinition theme, HandInView view, PanelAnchor anchor, int maxWidth) {
        resolve(view);
        held = countHeld(view);
        Insets padding = theme.padding();
        int content = Math.max(font.width(request(view, view.tag() ? Component.literal(TAG_PREFIX + view.item()) : stack(0).getHoverName()))
                + ICON + GAP, font.width(HINT));
        int buttons = TalkboxButton.widthFor(font, OFFER) + GAP + TalkboxButton.widthFor(font, CANCEL);
        width = Math.min(maxWidth, Math.max(content, buttons) + padding.horizontal());
        height = ICON + GAP + font.lineHeight + GAP + TalkboxButton.HEIGHT + GAP + font.lineHeight + padding.vertical();
        x = anchor.left(width);
        y = anchor.top(width, height);
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, ThemeRenderer themeRenderer, HandInView view, int mouseX,
            int mouseY, float alpha) {
        Insets padding = theme.padding();
        themeRenderer.box(graphics, theme, x, y, width, height, alpha);
        int left = x + padding.left();
        int cursor = y + padding.top();
        ItemStack shown = stack((int) (Util.getMillis() / TAG_CYCLE_MS));
        graphics.renderItem(shown, left, cursor);
        Component name = view.tag() ? Component.literal(TAG_PREFIX + view.item()) : shown.getHoverName();
        graphics.drawString(font, request(view, name), left + ICON + GAP, cursor + (ICON - font.lineHeight) / 2 + 1,
                UiColors.fade(theme.textColor(), alpha), false);
        cursor += ICON + GAP;
        boolean enough = held >= view.count();
        graphics.drawString(font, Component.translatableWithFallback(HAVE_KEY, HAVE_FALLBACK, held), left, cursor,
                UiColors.fade(enough ? UiColors.RESULT_SUCCESS : UiColors.CANNOT_AFFORD, alpha), false);
        cursor += font.lineHeight + GAP;
        offer.place(left, cursor, TalkboxButton.widthFor(font, OFFER));
        offer.setEnabled(enough);
        cancel.place(left + offer.width() + GAP, cursor, TalkboxButton.widthFor(font, CANCEL));
        offer.render(graphics, font, OFFER, mouseX, mouseY, alpha);
        cancel.render(graphics, font, CANCEL, mouseX, mouseY, alpha);
        cursor += TalkboxButton.HEIGHT + GAP;
        graphics.drawString(font, HINT, left, cursor, UiColors.fade(UiColors.SCREEN_MUTED, alpha), false);
    }

    public boolean canOffer(HandInView view) {
        return held >= view.count();
    }

    public TalkboxButton offerButton() {
        return offer;
    }

    public TalkboxButton cancelButton() {
        return cancel;
    }

    private static Component request(HandInView view, Component name) {
        return Component.translatableWithFallback(REQUEST_KEY, REQUEST_FALLBACK, view.count(), name);
    }

    private ItemStack stack(int index) {
        return options.isEmpty() ? new ItemStack(Items.BARRIER) : options.get(Math.floorMod(index, options.size()));
    }

    private void resolve(HandInView view) {
        if (view.equals(cachedView)) {
            return;
        }
        cachedView = view;
        List<ItemStack> found = new ArrayList<>();
        if (view.tag()) {
            BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, McIds.toMc(view.item()))).ifPresent(set -> {
                for (Holder<Item> holder : set) {
                    found.add(new ItemStack(holder));
                }
            });
        } else {
            BuiltInRegistries.ITEM.getOptional(McIds.toMc(view.item())).ifPresent(item -> found.add(new ItemStack(item)));
        }
        options = found;
    }

    private int countHeld(HandInView view) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return 0;
        }
        Inventory inventory = minecraft.player.getInventory();
        TagKey<Item> tag = view.tag() ? TagKey.create(Registries.ITEM, McIds.toMc(view.item())) : null;
        int total = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            boolean matches = tag != null ? stack.is(tag) : McIds.fromMc(BuiltInRegistries.ITEM.getKey(stack.getItem())).equals(view.item());
            if (matches) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
