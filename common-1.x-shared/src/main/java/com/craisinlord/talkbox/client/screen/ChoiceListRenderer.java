package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.GuiQuads;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.ChoiceWindow;
import com.craisinlord.talkbox.core.present.layout.PanelAnchor;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition.ChoiceColors;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class ChoiceListRenderer {
    public static final int ROW_SPACING = 3;
    public static final int MAX_NUMBERED = 9;
    public static final int SCROLL_STEP = 18;
    private static final int HIGHLIGHT_INSET = 2;
    private static final int MORE_HEIGHT = 3;
    private static final String SELECTED_MARKER = "> ";
    private static final String NUMBER_SUFFIX = ". ";

    private final ThemeRenderer themeRenderer;
    private final DrawListRenderer drawListRenderer;
    private final DrawList drawList = new DrawList();
    private final ChoiceWindow window = new ChoiceWindow();
    private List<ChoiceView> shown = List.of();
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int rowsTop;
    private int[] rowTops = new int[0];
    private int[] rowHeights = new int[0];
    private int[] textWidths = new int[0];
    private int[] textOffsets = new int[0];
    private int rowCount;

    public ChoiceListRenderer(ThemeRenderer themeRenderer, DrawListRenderer drawListRenderer) {
        this.themeRenderer = themeRenderer;
        this.drawListRenderer = drawListRenderer;
    }

    public void layout(Font font, ThemeDefinition theme, ConversationView view, PanelAnchor anchor, int maxWidth) {
        Insets padding = theme.padding();
        List<ChoiceView> choices = view.choices();
        rowCount = choices.size();
        if (!choices.equals(shown)) {
            shown = choices;
            window.reset();
        }
        if (rowTops.length != rowCount) {
            rowTops = new int[rowCount];
            rowHeights = new int[rowCount];
            textWidths = new int[rowCount];
            textOffsets = new int[rowCount];
        }
        int markerWidth = font.width(SELECTED_MARKER);
        int widest = 0;
        int top = 0;
        for (int i = 0; i < rowCount; i++) {
            int lead = markerWidth + font.width(prefix(i));
            textWidths[i] = Math.max(1, maxWidth - padding.horizontal() - lead);
            TextLayout text = view.choiceLayout(i, textWidths[i]);
            float textWidth = text == null ? font.width(choices.get(i).text()) : text.width();
            float textHeight = text == null ? font.lineHeight : text.height();
            rowTops[i] = top;
            rowHeights[i] = Math.max(font.lineHeight, (int) Math.ceil(textHeight));
            textOffsets[i] = text == null || text.glyphCount() == 0 ? 0 : Math.round(text.glyphY(0));
            widest = Math.max(widest, lead + (int) Math.ceil(textWidth));
            top += rowHeights[i] + ROW_SPACING;
        }
        panelWidth = Math.min(maxWidth, widest + padding.horizontal());
        int content = Math.max(0, top - ROW_SPACING);
        int room = anchor.room(panelWidth, content + padding.vertical());
        window.resize(content, Math.max(font.lineHeight, room - padding.vertical()));
        int selected = view.selectedChoice();
        if (selected >= 0 && selected < rowCount) {
            window.follow(selected, rowTops[selected], rowHeights[selected]);
        }
        panelHeight = window.visibleHeight() + padding.vertical();
        panelX = anchor.left(panelWidth);
        panelY = Math.max(0, anchor.top(panelWidth, panelHeight));
        rowsTop = panelY + padding.top();
    }

    public void hidden() {
        shown = List.of();
    }

    public boolean scroll(double mouseX, double mouseY, double delta) {
        return mouseX >= panelX && mouseX < panelX + panelWidth && mouseY >= panelY && mouseY < panelY + panelHeight
                && window.scroll(-delta * SCROLL_STEP);
    }

    public void hold(int row) {
        window.hold(row);
    }

    public void render(GuiGraphics graphics, Font font, ThemeDefinition theme, ConversationView view, float alpha) {
        if (rowCount == 0) {
            return;
        }
        List<ChoiceView> choices = view.choices();
        int selected = view.selectedChoice();
        themeRenderer.box(graphics, theme, panelX, panelY, panelWidth, panelHeight, alpha);
        ChoiceColors colors = theme.choiceColors();
        int textX = panelX + theme.padding().left();
        int markerWidth = font.width(SELECTED_MARKER);
        int inset = Math.max(HIGHLIGHT_INSET, theme.box().frame());
        boolean scrolls = window.scrolls();
        if (scrolls) {
            graphics.enableScissor(panelX, rowsTop - 1, panelX + panelWidth, rowsTop + window.visibleHeight());
        }
        for (int i = 0; i < rowCount && i < choices.size(); i++) {
            if (scrolls && !window.shows(rowTops[i], rowHeights[i])) {
                continue;
            }
            ChoiceView choice = choices.get(i);
            int y = rowsTop + rowTops[i] - window.offset();
            int labelY = y + textOffsets[i];
            boolean isSelected = i == selected;
            if (isSelected) {
                GuiQuads.fill(graphics.bufferSource(), graphics.pose().last().pose(), panelX + inset, y - 1,
                        panelX + panelWidth - inset, y + rowHeights[i], UiColors.fade(UiColors.CHOICE_HIGHLIGHT, alpha));
                graphics.flush();
            }
            int color = UiColors.fade(colorFor(colors, choice, isSelected), alpha);
            if (!UiColors.visibleText(color)) {
                continue;
            }
            if (isSelected) {
                graphics.drawString(font, SELECTED_MARKER, textX, labelY, color, false);
            }
            String prefix = prefix(i);
            int prefixX = textX + markerWidth;
            graphics.drawString(font, prefix, prefixX, labelY, color, false);
            int choiceX = prefixX + font.width(prefix);
            if (view.fillChoice(i, drawList, textWidths[i])) {
                drawListRenderer.render(graphics, drawList, choiceX, y, 1f);
            } else {
                graphics.drawString(font, choice.text(), choiceX, y, color, false);
            }
        }
        if (scrolls) {
            graphics.disableScissor();
            renderMore(graphics, UiColors.fade(colors.normal(), alpha));
        }
    }

    private void renderMore(GuiGraphics graphics, int color) {
        if (window.moreAbove()) {
            arrow(graphics, Math.max(panelY, rowsTop - MORE_HEIGHT - 1), true, color);
        }
        if (window.moreBelow()) {
            arrow(graphics, Math.min(panelY + panelHeight - MORE_HEIGHT, rowsTop + window.visibleHeight() + 1), false, color);
        }
    }

    private void arrow(GuiGraphics graphics, int y, boolean up, int color) {
        int center = panelX + panelWidth / 2;
        for (int line = 0; line < MORE_HEIGHT; line++) {
            int half = up ? line : MORE_HEIGHT - 1 - line;
            graphics.fill(center - half, y + line, center + half + 1, y + line + 1, color);
        }
    }

    public int hitTest(double mouseX, double mouseY) {
        if (mouseX < panelX || mouseX >= panelX + panelWidth || mouseY < rowsTop) {
            return TalkboxScreenConstants.NONE;
        }
        if (window.scrolls() && mouseY >= rowsTop + window.visibleHeight()) {
            return TalkboxScreenConstants.NONE;
        }
        for (int i = 0; i < rowCount; i++) {
            if (mouseY < rowsTop + rowTops[i] - window.offset() + rowHeights[i] + ROW_SPACING) {
                return i;
            }
        }
        return TalkboxScreenConstants.NONE;
    }

    private static int colorFor(ChoiceColors colors, ChoiceView choice, boolean selected) {
        if (choice.locked()) {
            return colors.locked();
        }
        if (selected) {
            return colors.hover();
        }
        return choice.dimmed() ? colors.dimmed() : colors.normal();
    }

    private static String prefix(int index) {
        return index < MAX_NUMBERED ? (index + 1) + NUMBER_SUFFIX : "";
    }
}
