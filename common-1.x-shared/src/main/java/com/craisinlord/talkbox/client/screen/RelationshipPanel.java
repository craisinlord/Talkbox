package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.journal.RelationshipEntry;
import com.craisinlord.talkbox.core.client.journal.RelationshipRow;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class RelationshipPanel {
    static final int ENTRY_GAP = 8;
    static final int BAR_GAP = 3;
    static final int BAR_HEIGHT = 4;
    static final int TICK_OVERHANG = 1;
    static final int SECTION_GAP = 6;
    static final int TOOLTIP_WIDTH = 200;
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.journal.people.empty",
            "You haven't gotten to know anyone yet.");
    private static final Component FACTIONS = Component.translatableWithFallback("talkbox.journal.people.factions", "Factions");
    private static final Component GIFTED = Component.translatableWithFallback("talkbox.journal.people.gifted", "Gift given today");

    private final Font font;
    private Component tooltip;
    private int tooltipX;
    private int tooltipY;

    RelationshipPanel(Font font) {
        this.font = font;
    }

    int entryHeight() {
        return font.lineHeight + BAR_GAP + BAR_HEIGHT + ENTRY_GAP;
    }

    int contentHeight(List<RelationshipEntry> npcs, List<RelationshipEntry> factions) {
        int height = npcs.size() * entryHeight();
        if (!factions.isEmpty()) {
            height += (npcs.isEmpty() ? 0 : SECTION_GAP) + font.lineHeight + BAR_GAP + factions.size() * entryHeight();
        }
        return height;
    }

    void render(GuiGraphics graphics, ThemeDefinition theme, List<RelationshipEntry> npcs, List<RelationshipEntry> factions, int x, int top,
            int bottom, int width, int scroll, int mouseX, int mouseY) {
        if (npcs.isEmpty() && factions.isEmpty()) {
            graphics.drawString(font, EMPTY, x, top, theme.textColor(), false);
            return;
        }
        graphics.enableScissor(x, top, x + width, bottom);
        int y = top - scroll;
        tooltip = null;
        for (RelationshipEntry entry : npcs) {
            entry(graphics, theme, entry, x, y, width, top, bottom, mouseX, mouseY);
            y += entryHeight();
        }
        if (!factions.isEmpty()) {
            if (!npcs.isEmpty()) {
                y += SECTION_GAP;
            }
            if (visible(y, top, bottom)) {
                graphics.drawString(font, FACTIONS, x, y, theme.choiceColors().dimmed(), false);
                graphics.fill(x, y + font.lineHeight, x + width, y + font.lineHeight + 1, UiColors.RELATIONSHIP_RULE);
            }
            y += font.lineHeight + BAR_GAP;
            for (RelationshipEntry entry : factions) {
                entry(graphics, theme, entry, x, y, width, top, bottom, mouseX, mouseY);
                y += entryHeight();
            }
        }
        graphics.disableScissor();
        if (tooltip != null) {
            graphics.renderTooltip(font, font.split(tooltip, TOOLTIP_WIDTH), tooltipX, tooltipY);
        }
    }

    private void entry(GuiGraphics graphics, ThemeDefinition theme, RelationshipEntry entry, int x, int y, int width, int top, int bottom,
            int mouseX, int mouseY) {
        if (y + entryHeight() < top || y > bottom) {
            return;
        }
        RelationshipRow row = RelationshipRow.of(entry, x, width, font::width);
        graphics.drawString(font, row.tier(), row.tierX(), y, theme.textColor(), false);
        if (row.giftX() != RelationshipRow.NONE) {
            graphics.drawString(font, RelationshipRow.GIFT_MARK, row.giftX(), y, UiColors.RELATIONSHIP_GIFT, false);
        }
        graphics.drawString(font, row.name(), x, y, theme.nameColor(), false);
        if (!row.title().isEmpty()) {
            graphics.drawString(font, row.title(), row.titleX(), y, UiColors.SCREEN_MUTED, false);
        }
        bar(graphics, theme, entry, x, y + font.lineHeight + BAR_GAP, width);
        RelationshipRow.Hover hover = row.hover(mouseX, mouseY, y, font.lineHeight, top, bottom);
        if (hover != RelationshipRow.Hover.NONE) {
            tooltipX = row.tooltipX(hover);
            tooltipY = RelationshipRow.tooltipY(y + entryHeight());
            tooltip = hover == RelationshipRow.Hover.GIFT ? GIFTED : full(entry);
        }
    }

    private static Component full(RelationshipEntry entry) {
        return Component.literal(entry.title().isEmpty() ? entry.name() : entry.name() + "\n" + entry.title());
    }

    private void bar(GuiGraphics graphics, ThemeDefinition theme, RelationshipEntry entry, int x, int y, int width) {
        graphics.fill(x, y, x + width, y + BAR_HEIGHT, UiColors.RELATIONSHIP_TRACK);
        int zero = x + (int) Math.round(width * entry.position(0));
        int value = x + (int) Math.round(width * entry.fraction());
        int fill = entry.value() < 0 ? UiColors.RELATIONSHIP_LOW : theme.nameColor();
        graphics.fill(Math.min(zero, value), y, Math.max(zero, value), y + BAR_HEIGHT, fill);
        for (Double tick : entry.ticks()) {
            int tickX = x + (int) Math.round(width * entry.position(tick));
            if (tickX > x && tickX < x + width) {
                graphics.fill(tickX, y - TICK_OVERHANG, tickX + 1, y + BAR_HEIGHT + TICK_OVERHANG, UiColors.RELATIONSHIP_TICK);
            }
        }
        graphics.fill(value, y - TICK_OVERHANG, Math.min(x + width, value + 1), y + BAR_HEIGHT + TICK_OVERHANG, UiColors.RELATIONSHIP_MARKER);
    }

    private boolean visible(int y, int top, int bottom) {
        return y + font.lineHeight >= top && y <= bottom;
    }
}
