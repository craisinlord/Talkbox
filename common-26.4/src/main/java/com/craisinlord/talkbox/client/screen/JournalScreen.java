package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.client.input.ControllerScreen;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.input.ControlContext;
import com.craisinlord.talkbox.core.client.input.ControllerAction;
import com.craisinlord.talkbox.core.client.journal.JournalQuest;
import com.craisinlord.talkbox.core.client.journal.QuestText;
import com.craisinlord.talkbox.core.client.journal.RelationshipEntry;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import com.craisinlord.talkbox.client.render.TbGraphics;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;

public final class JournalScreen extends Screen implements ControllerScreen {
    public static final int MAX_PANEL_WIDTH = 320;
    public static final int MARGIN = 24;
    public static final int ENTRY_GAP = 6;
    public static final int INDENT = 8;
    public static final int SCROLL_STEP_LINES = 3;
    private static final Component TITLE = Component.translatableWithFallback("talkbox.journal.title", "Journal");
    private static final Component EMPTY = Component.translatableWithFallback("talkbox.journal.empty", "No quests yet.");
    private static final Component HINT = Component.translatableWithFallback("talkbox.journal.hint",
            "Click a quest to track it. Esc to close.");
    private static final Component PEOPLE_HINT = Component.translatableWithFallback("talkbox.journal.people.hint", "Esc to close.");
    private static final Component TAB_QUESTS = Component.translatableWithFallback("talkbox.journal.tab.quests", "Quests");
    private static final Component TAB_PEOPLE = Component.translatableWithFallback("talkbox.journal.tab.people", "People");
    private static final Component SETTINGS = Component.translatableWithFallback("talkbox.journal.settings", "Settings");
    private static final Component ABANDON = Component.translatableWithFallback("talkbox.journal.abandon", "[Abandon quest]");
    private static final Component ABANDON_CONFIRM = Component.translatableWithFallback("talkbox.journal.abandon_confirm",
            "[Click again to abandon]");
    public static final int TAB_GAP = 10;

    private enum Tab { QUESTS, PEOPLE }

    private final TalkboxClientController controller;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final List<Row> rows = new ArrayList<>();
    private int builtRevision = -1;
    private int builtWidth = -1;
    private ThemeDefinition builtTheme;
    private Language builtLanguage;
    private long builtSecond = -1;
    private boolean builtTimed;
    private TbId confirmAbandon;
    private int contentHeight;
    private int scroll;
    private int listTop;
    private int listBottom;
    private int listX;
    private int tabsY;
    private int questsTabX;
    private int peopleTabX;
    private int settingsX;
    private int selectedQuest = -1;
    private Tab tab = Tab.QUESTS;
    private RelationshipPanel people;

    public JournalScreen(TalkboxClientController controller) {
        super(TITLE);
        this.controller = controller;
    }

    private ThemeDefinition theme() {
        return controller.content().theme(controller.serverSettings().defaultTheme(), null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor source) {
        int mouseX = source.mouseX();
        int mouseY = source.mouseY();
        float partialTick = source.partialTicks();
        super.extractRenderState(source);
        TbGraphics graphics = new TbGraphics(source);
        ThemeDefinition theme = theme();
        Insets padding = theme.padding();
        int panelWidth = Math.min(MAX_PANEL_WIDTH, width - MARGIN * 2);
        int panelHeight = height - MARGIN * 2;
        int panelX = (width - panelWidth) / 2;
        int panelY = MARGIN;
        themeRenderer.box(graphics, theme, panelX, panelY, panelWidth, panelHeight, 1f);
        listX = panelX + padding.left();
        int innerWidth = panelWidth - padding.horizontal();
        graphics.text(font, TITLE, listX, panelY + padding.top(), theme.nameColor());
        tabsY = panelY + padding.top();
        peopleTabX = listX + innerWidth - font.width(TAB_PEOPLE);
        questsTabX = peopleTabX - TAB_GAP - font.width(TAB_QUESTS);
        settingsX = questsTabX - TAB_GAP * 2 - font.width(SETTINGS);
        graphics.text(font, SETTINGS, settingsX, tabsY, overSettings(mouseX, mouseY)
                ? theme.choiceColors().hover() : theme.choiceColors().dimmed());
        graphics.text(font, TAB_QUESTS, questsTabX, tabsY, tabColor(theme, Tab.QUESTS, mouseX, mouseY));
        graphics.text(font, TAB_PEOPLE, peopleTabX, tabsY, tabColor(theme, Tab.PEOPLE, mouseX, mouseY));
        int underlineX = tab == Tab.QUESTS ? questsTabX : peopleTabX;
        int underlineWidth = font.width(tab == Tab.QUESTS ? TAB_QUESTS : TAB_PEOPLE);
        graphics.fill(underlineX, tabsY + font.lineHeight, underlineX + underlineWidth, tabsY + font.lineHeight + 1, theme.nameColor());
        listTop = panelY + padding.top() + font.lineHeight + ENTRY_GAP;
        listBottom = panelY + panelHeight - padding.bottom() - font.lineHeight - ENTRY_GAP;
        graphics.text(font, tab == Tab.QUESTS ? HINT : PEOPLE_HINT, listX, listBottom + ENTRY_GAP, UiColors.SCREEN_MUTED);
        ControllerHintBar.render(graphics, font, controlContext(), width, height);
        if (tab == Tab.PEOPLE) {
            renderPeople(graphics, theme, innerWidth, mouseX, mouseY);
            return;
        }
        rebuild(theme, innerWidth);
        if (rows.isEmpty()) {
            graphics.text(font, EMPTY, listX, listTop, theme.textColor());
            return;
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - (listBottom - listTop))));
        graphics.scissor(listX, listTop, listX + innerWidth, listBottom);
        TbId chosen = selectedQuestId();
        for (Row row : rows) {
            int y = listTop + row.y() - scroll;
            if (y + font.lineHeight < listTop || y > listBottom) {
                continue;
            }
            boolean hovered = row.quest() != null && (row.header() || row.abandon()) && hit(row, mouseX, mouseY, innerWidth);
            if (row.header() && row.quest() != null && row.quest().equals(chosen)) {
                graphics.fill(listX, y, listX + innerWidth, y + font.lineHeight, UiColors.ROW_SELECTED);
            }
            int color = hovered ? theme.choiceColors().hover() : row.color();
            graphics.text(font, row.text(), listX + row.indent(), y, color);
        }
        graphics.endScissor();
    }

    private void renderPeople(TbGraphics graphics, ThemeDefinition theme, int innerWidth, int mouseX, int mouseY) {
        if (people == null) {
            people = new RelationshipPanel(font);
        }
        List<RelationshipEntry> npcs = controller.journal().relationships();
        List<RelationshipEntry> factions = controller.journal().factions();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, people.contentHeight(npcs, factions) - (listBottom - listTop))));
        people.render(graphics, theme, npcs, factions, listX, listTop, listBottom, innerWidth, scroll, mouseX, mouseY);
    }

    private int tabColor(ThemeDefinition theme, Tab which, double mouseX, double mouseY) {
        if (tab == which) {
            return theme.nameColor();
        }
        return overTab(which, mouseX, mouseY) ? theme.choiceColors().hover() : theme.choiceColors().dimmed();
    }

    private boolean overTab(Tab which, double mouseX, double mouseY) {
        int x = which == Tab.QUESTS ? questsTabX : peopleTabX;
        int w = font.width(which == Tab.QUESTS ? TAB_QUESTS : TAB_PEOPLE);
        return mouseY >= tabsY && mouseY < tabsY + font.lineHeight + 1 && mouseX >= x && mouseX < x + w;
    }

    private boolean overSettings(double mouseX, double mouseY) {
        return mouseY >= tabsY && mouseY < tabsY + font.lineHeight + 1 && mouseX >= settingsX
                && mouseX < settingsX + font.width(SETTINGS);
    }

    private void openSettings() {
        if (minecraft != null) {
            McScreens.open(TalkboxClient.createSettingsScreen(this));
        }
    }

    private List<TbId> questHeaders() {
        List<TbId> ids = new ArrayList<>();
        for (JournalQuest quest : controller.journal().entries()) {
            ids.add(quest.id());
        }
        return ids;
    }

    private TbId selectedQuestId() {
        List<TbId> ids = questHeaders();
        return selectedQuest >= 0 && selectedQuest < ids.size() ? ids.get(selectedQuest) : null;
    }

    private void moveQuestSelection(int delta) {
        List<TbId> ids = questHeaders();
        if (ids.isEmpty()) {
            selectedQuest = -1;
            return;
        }
        selectedQuest = selectedQuest < 0 ? 0 : Math.floorMod(selectedQuest + delta, ids.size());
        TbId id = ids.get(selectedQuest);
        for (Row row : rows) {
            if (row.header() && id.equals(row.quest())) {
                int visible = listBottom - listTop;
                if (row.y() < scroll) {
                    scroll = row.y();
                } else if (row.y() + font.lineHeight > scroll + visible) {
                    scroll = row.y() + font.lineHeight - visible;
                }
                return;
            }
        }
    }

    @Override
    public ControlContext controlContext() {
        return ControlContext.JOURNAL;
    }

    @Override
    public void onControl(ControllerAction action, boolean pressed) {
        if (!pressed) {
            return;
        }
        switch (action) {
            case BACK -> onClose();
            case SECONDARY -> openSettings();
            case TAB_PREVIOUS -> switchTab(Tab.QUESTS);
            case TAB_NEXT -> switchTab(Tab.PEOPLE);
            case UP -> {
                if (tab == Tab.QUESTS) {
                    moveQuestSelection(-1);
                } else {
                    scroll = Math.max(0, scroll - SCROLL_STEP_LINES * font.lineHeight);
                }
            }
            case DOWN -> {
                if (tab == Tab.QUESTS) {
                    moveQuestSelection(1);
                } else {
                    scroll += SCROLL_STEP_LINES * font.lineHeight;
                }
            }
            case ADVANCE -> {
                TbId id = selectedQuestId();
                if (tab == Tab.QUESTS && id != null) {
                    controller.journal().find(id).ifPresent(quest -> controller.trackQuest(id, !quest.tracked()));
                }
            }
            default -> {
            }
        }
    }

    private void switchTab(Tab which) {
        if (tab != which) {
            tab = which;
            scroll = 0;
        }
    }

    private boolean clickTab(double mouseX, double mouseY) {
        if (overSettings(mouseX, mouseY)) {
            openSettings();
            return true;
        }
        for (Tab which : Tab.values()) {
            if (overTab(which, mouseX, mouseY)) {
                switchTab(which);
                return true;
            }
        }
        return false;
    }

    private void rebuild(ThemeDefinition theme, int innerWidth) {
        int revision = controller.journal().revision();
        long now = controller.nowMillis();
        long second = now / 1000L;
        Language language = Language.getInstance();
        if (revision == builtRevision && innerWidth == builtWidth && theme == builtTheme && language == builtLanguage
                && (!builtTimed || second == builtSecond)) {
            return;
        }
        builtTheme = theme;
        builtLanguage = language;
        builtRevision = revision;
        builtWidth = innerWidth;
        builtSecond = second;
        builtTimed = false;
        rows.clear();
        QuestText text = controller.questText();
        int y = 0;
        for (JournalQuest quest : controller.journal().entries()) {
            builtTimed |= quest.timerMillis(now) >= 0 || quest.cooldownMillis(now) > 0;
            int headerColor = quest.isOpen() ? theme.nameColor() : theme.choiceColors().dimmed();
            for (FormattedCharSequence line : split(JournalText.header(quest), innerWidth)) {
                rows.add(new Row(line, 0, y, headerColor, quest.id(), quest.tracked(), true, false));
                y += font.lineHeight;
            }
            for (QuestText.Line detail : text.details(quest, now)) {
                y = addLines(detail.text(), INDENT, y, detailColor(theme, detail.kind()), quest, innerWidth);
            }
            if (!quest.journal().isEmpty()) {
                y = addLines(quest.journal(), INDENT, y, theme.textColor(), quest, innerWidth);
            }
            for (QuestText.Line objective : text.objectives(quest)) {
                y = addLines(objective.text(), INDENT + objective.depth() * INDENT, y, objectiveColor(theme, objective.kind()), quest, innerWidth);
            }
            if (quest.canAbandon()) {
                Component label = quest.id().equals(confirmAbandon) ? ABANDON_CONFIRM : ABANDON;
                rows.add(new Row(label.getVisualOrderText(), INDENT, y, UiColors.QUEST_FAILED, quest.id(), quest.tracked(), false, true));
                y += font.lineHeight;
            }
            y += ENTRY_GAP;
        }
        contentHeight = y;
    }

    private int addLines(String value, int indent, int y, int color, JournalQuest quest, int innerWidth) {
        for (FormattedCharSequence line : split(value, innerWidth - indent)) {
            rows.add(new Row(line, indent, y, color, quest.id(), quest.tracked(), false, false));
            y += font.lineHeight;
        }
        return y;
    }

    private static int detailColor(ThemeDefinition theme, QuestText.Kind kind) {
        return switch (kind) {
            case TIMER -> UiColors.QUEST_TIMER;
            case FAILED -> UiColors.QUEST_FAILED;
            default -> theme.choiceColors().dimmed();
        };
    }

    private static int objectiveColor(ThemeDefinition theme, QuestText.Kind kind) {
        return switch (kind) {
            case OBJECTIVE_DONE, OBJECTIVE_IDLE -> theme.choiceColors().dimmed();
            case GROUP -> theme.nameColor();
            default -> theme.textColor();
        };
    }

    private void clickAbandon(TbId quest) {
        if (quest.equals(confirmAbandon)) {
            confirmAbandon = null;
            controller.abandonQuest(quest);
        } else {
            confirmAbandon = quest;
        }
        builtRevision = -1;
    }

    private List<FormattedCharSequence> split(String text, int width) {
        return font.split(FormattedText.of(text), Math.max(1, width));
    }

    private boolean hit(Row row, double mouseX, double mouseY, int innerWidth) {
        int y = listTop + row.y() - scroll;
        return mouseY >= Math.max(listTop, y) && mouseY < Math.min(listBottom, y + font.lineHeight)
                && mouseX >= listX && mouseX < listX + innerWidth;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (clickTab(event.x(), event.y())) {
            return true;
        }
        if (tab == Tab.PEOPLE) {
            return super.mouseClicked(event, doubleClick);
        }
        for (Row row : rows) {
            if (row.abandon() && row.quest() != null && hit(row, event.x(), event.y(), builtWidth)) {
                clickAbandon(row.quest());
                return true;
            }
        }
        if (confirmAbandon != null) {
            confirmAbandon = null;
            builtRevision = -1;
        }
        for (Row row : rows) {
            if (row.header() && row.quest() != null && hit(row, event.x(), event.y(), builtWidth)) {
                controller.trackQuest(row.quest(), !row.tracked());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        scroll = Math.max(0, scroll - (int) Math.signum(scrollY) * SCROLL_STEP_LINES * font.lineHeight);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record Row(FormattedCharSequence text, int indent, int y, int color, TbId quest, boolean tracked, boolean header,
            boolean abandon) {}
}
