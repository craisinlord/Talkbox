package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.conversation.HandInView;
import com.craisinlord.talkbox.core.client.journal.RelationshipRow;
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
    public static final int ROW_GAP = 2;
    public static final long TAG_CYCLE_MS = 1000L;
    private static final String PROGRESS_KEY = "talkbox.hand_in.progress";
    private static final String PROGRESS_FALLBACK = "%s / %s";
    private static final String TAG_PREFIX = "#";
    private static final Component OFFER = Component.translatableWithFallback("talkbox.hand_in.offer", "Offer");
    private static final Component CANCEL = Component.translatableWithFallback("talkbox.hand_in.cancel", "Cancel");
    private static final Component HINT = Component.translatableWithFallback("talkbox.hand_in.hint", "Enter: offer, Esc: cancel");

    private final TalkboxButton offer = new TalkboxButton();
    private final TalkboxButton cancel = new TalkboxButton();
    private HandInView cachedView;
    private List<List<ItemStack>> options = List.of();
    private int[] held = new int[0];
    private int x;
    private int y;
    private int width;
    private int height;

    public void layout(Font font, ThemeDefinition theme, HandInView view, PanelAnchor anchor, int maxWidth) {
        resolve(view);
        held = countHeld(view);
        Insets padding = theme.padding();
        int content = font.width(HINT);
        for (int row = 0; row < view.items().size(); row++) {
            int rowWidth = ICON + GAP + font.width(name(view.items().get(row), stack(row, 0))) + GAP * 2 + font.width(progress(view, row));
            content = Math.max(content, rowWidth);
        }
        int buttons = TalkboxButton.widthFor(font, OFFER) + GAP + TalkboxButton.widthFor(font, CANCEL);
        int rows = view.items().size();
        width = Math.min(maxWidth, Math.max(content, buttons) + padding.horizontal());
        height = rows * ICON + (rows - 1) * ROW_GAP + GAP + TalkboxButton.HEIGHT + GAP + font.lineHeight + padding.vertical();
        x = anchor.left(width);
        y = anchor.top(width, height);
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, ThemeRenderer themeRenderer, HandInView view, int mouseX,
            int mouseY, float alpha) {
        Insets padding = theme.padding();
        themeRenderer.box(graphics, theme, x, y, width, height, alpha);
        int left = x + padding.left();
        int right = x + width - padding.right();
        int cursor = y + padding.top();
        int frame = (int) (Util.getMillis() / TAG_CYCLE_MS);
        for (int row = 0; row < view.items().size(); row++) {
            ItemStack shown = stack(row, frame);
            graphics.renderItem(shown, left, cursor);
            Component progress = progress(view, row);
            int progressWidth = font.width(progress);
            int textY = cursor + (ICON - font.lineHeight) / 2 + 1;
            int nameX = left + ICON + GAP;
            String name = RelationshipRow.ellipsize(name(view.items().get(row), shown), right - progressWidth - GAP * 2 - nameX, font::width);
            graphics.drawString(font, name, nameX, textY, UiColors.fade(theme.textColor(), alpha), false);
            graphics.drawString(font, progress, right - progressWidth, textY,
                    UiColors.fade(met(view, row) ? UiColors.RESULT_SUCCESS : UiColors.CANNOT_AFFORD, alpha), false);
            cursor += ICON + ROW_GAP;
        }
        cursor += GAP - ROW_GAP;
        offer.place(left, cursor, TalkboxButton.widthFor(font, OFFER));
        offer.setEnabled(canOffer(view));
        cancel.place(left + offer.width() + GAP, cursor, TalkboxButton.widthFor(font, CANCEL));
        offer.render(graphics, font, OFFER, mouseX, mouseY, alpha);
        cancel.render(graphics, font, CANCEL, mouseX, mouseY, alpha);
        cursor += TalkboxButton.HEIGHT + GAP;
        graphics.drawString(font, HINT, left, cursor, UiColors.fade(UiColors.SCREEN_MUTED, alpha), false);
    }

    public boolean canOffer(HandInView view) {
        if (!view.equals(cachedView)) {
            return false;
        }
        for (int row = 0; row < view.items().size(); row++) {
            if (!met(view, row)) {
                return false;
            }
        }
        return true;
    }

    public TalkboxButton offerButton() {
        return offer;
    }

    public TalkboxButton cancelButton() {
        return cancel;
    }

    private boolean met(HandInView view, int row) {
        return row < held.length && held[row] >= view.items().get(row).count();
    }

    private Component progress(HandInView view, int row) {
        return Component.translatableWithFallback(PROGRESS_KEY, PROGRESS_FALLBACK, row < held.length ? held[row] : 0,
                view.items().get(row).count());
    }

    private static String name(HandInView.Entry entry, ItemStack shown) {
        return entry.tag() ? TAG_PREFIX + entry.item() : shown.getHoverName().getString();
    }

    private ItemStack stack(int row, int frame) {
        List<ItemStack> choices = row < options.size() ? options.get(row) : List.of();
        return choices.isEmpty() ? new ItemStack(Items.BARRIER) : choices.get(Math.floorMod(frame, choices.size()));
    }

    private void resolve(HandInView view) {
        if (view.equals(cachedView)) {
            return;
        }
        cachedView = view;
        List<List<ItemStack>> resolved = new ArrayList<>();
        for (HandInView.Entry entry : view.items()) {
            List<ItemStack> found = new ArrayList<>();
            if (entry.tag()) {
                BuiltInRegistries.ITEM.getTag(TagKey.create(Registries.ITEM, McIds.toMc(entry.item()))).ifPresent(set -> {
                    for (Holder<Item> holder : set) {
                        found.add(new ItemStack(holder));
                    }
                });
            } else {
                BuiltInRegistries.ITEM.getOptional(McIds.toMc(entry.item())).ifPresent(item -> found.add(new ItemStack(item)));
            }
            resolved.add(found);
        }
        options = resolved;
    }

    private static int[] countHeld(HandInView view) {
        int[] totals = new int[view.items().size()];
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return totals;
        }
        Inventory inventory = minecraft.player.getInventory();
        for (int row = 0; row < totals.length; row++) {
            HandInView.Entry entry = view.items().get(row);
            totals[row] = entry.stored();
            TagKey<Item> tag = entry.tag() ? TagKey.create(Registries.ITEM, McIds.toMc(entry.item())) : null;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.isEmpty()) {
                    continue;
                }
                boolean matches = tag != null ? stack.is(tag) : McIds.fromMc(BuiltInRegistries.ITEM.getKey(stack.getItem())).equals(entry.item());
                if (matches) {
                    totals[row] += stack.getCount();
                }
            }
        }
        return totals;
    }
}
