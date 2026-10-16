package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.client.platform.McScreens;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.journal.JournalQuest;
import com.craisinlord.talkbox.core.client.journal.QuestText;
import com.craisinlord.talkbox.core.client.journal.RelationshipRow;
import com.craisinlord.talkbox.core.client.waypoint.WaypointNavigator;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.locale.Language;

public final class QuestTracker {
    public static final int MARGIN = 4;
    public static final int MAX_WIDTH = 160;
    public static final int MAX_QUESTS = 3;
    public static final int INDENT = 6;
    public static final float OPACITY = 0.75f;
    public static final long CHECK_MILLIS = 100;

    private final TalkboxClientController controller;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final List<Line> lines = new ArrayList<>();
    private Object builtKey;
    private long checkedAt = Long.MIN_VALUE;
    private int checkedJournal = -1;
    private int checkedWaypoints = -1;
    private ThemeDefinition checkedTheme;
    private Language checkedLanguage;
    private int width;

    public QuestTracker(TalkboxClientController controller) {
        this.controller = controller;
    }

    public void render(TbGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (McScreens.hudHidden() || McScreens.current() instanceof ConversationScreen) {
            return;
        }
        ThemeDefinition theme = controller.content().theme(controller.serverSettings().defaultTheme(), null);
        Font font = minecraft.font;
        rebuild(font, theme, viewer(minecraft));
        if (lines.isEmpty()) {
            return;
        }
        Insets padding = theme.padding();
        int height = lines.size() * font.lineHeight + padding.vertical();
        int boxWidth = width + padding.horizontal();
        int x = graphics.guiWidth() - boxWidth - MARGIN;
        int y = MARGIN;
        themeRenderer.box(graphics, theme, x, y, boxWidth, height, controller.preferences().highContrast() ? 1f : OPACITY);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            graphics.text(font, line.text(), x + padding.left() + line.indent(), y + padding.top() + i * font.lineHeight, line.color());
        }
    }

    private static WaypointNavigator.Viewer viewer(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return null;
        }
        return new WaypointNavigator.Viewer(McIds.dimension(minecraft.level), player.getX(), player.getY(), player.getZ(),
                player.getYRot());
    }

    private void rebuild(Font font, ThemeDefinition theme, WaypointNavigator.Viewer viewer) {
        long now = controller.nowMillis();
        int journal = controller.journal().revision();
        int waypoints = controller.waypoints().revision();
        Language language = Language.getInstance();
        if (journal == checkedJournal && waypoints == checkedWaypoints && theme == checkedTheme && language == checkedLanguage && now >= checkedAt
                && now - checkedAt < CHECK_MILLIS) {
            return;
        }
        checkedJournal = journal;
        checkedWaypoints = waypoints;
        checkedTheme = theme;
        checkedLanguage = language;
        checkedAt = now;
        List<String> hints = new ArrayList<>();
        List<JournalQuest> tracked = controller.journal().tracked();
        for (int q = 0; q < tracked.size() && q < MAX_QUESTS; q++) {
            JournalQuest quest = tracked.get(q);
            hints.add(Long.toString(quest.timerMillis(now) / 1000));
            controller.waypoints().all().stream().filter(w -> w.quest().equals(quest.id()))
                    .forEach(w -> hints.add(WaypointNavigator.hint(w, viewer).map(WaypointNavigator.Hint::text).orElse("")));
        }
        Object key = List.of(controller.journal().revision(), controller.waypoints().revision(), hints, theme, language);
        if (Objects.equals(key, builtKey)) {
            return;
        }
        builtKey = key;
        lines.clear();
        width = 0;
        QuestText text = controller.questText();
        for (int q = 0; q < tracked.size() && q < MAX_QUESTS; q++) {
            JournalQuest quest = tracked.get(q);
            String title = JournalText.title(quest);
            long timer = quest.timerMillis(now);
            if (timer >= 0) {
                title = title + "  " + text.trackerTimer(timer);
            }
            add(font, title, timer >= 0 ? UiColors.QUEST_TIMER : theme.nameColor(), 0);
            for (QuestText.Line line : text.objectives(quest, (objective, label) -> controller.waypoints().find(quest.id(), objective.key())
                    .flatMap(w -> WaypointNavigator.hint(w, viewer)).map(h -> h.text() + " " + label).orElse(label), true)) {
                int color = line.kind() == QuestText.Kind.GROUP ? theme.nameColor() : theme.textColor();
                add(font, line.text(), color, line.depth() * INDENT);
            }
        }
    }

    private void add(Font font, String text, int color, int indent) {
        String clipped = RelationshipRow.ellipsize(text, MAX_WIDTH - indent, font::width);
        lines.add(new Line(clipped, color, indent));
        width = Math.max(width, font.width(clipped) + indent);
    }

    private record Line(String text, int color, int indent) {}
}
