package com.craisinlord.talkbox.client.cinematic;

import com.craisinlord.talkbox.client.input.TalkboxKeyMappings;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.MarkupText;
import com.craisinlord.talkbox.client.render.ThemeRenderer;
import com.craisinlord.talkbox.client.render.UiColors;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.content.SpeakerStyle;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.IndicatorPlacement;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.LineDisplay;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.Insets;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class CinematicOverlay {
    public static final float TITLE_SCALE = 2.5f;
    public static final float SUBTITLE_SCALE = 1.25f;
    public static final float TITLE_WIDTH_FRACTION = 0.8f;
    public static final int TITLE_GAP = 6;
    public static final int MARGIN = 10;
    public static final int SUBTITLE_PADDING = 4;
    public static final int MAX_SUBTITLE_WIDTH = 320;
    public static final int SKIP_BAR_WIDTH = 72;
    public static final int SKIP_BAR_HEIGHT = 2;
    public static final int SKIP_GAP = 2;
    public static final float SKIP_IDLE_ALPHA = 0.55f;
    private static final String SKIP_KEY = "talkbox.cinematic.skip";
    private static final String SKIP_FALLBACK = "Hold %s to skip";
    private static final String CONTINUE_KEY = "talkbox.cinematic.continue";
    private static final String CONTINUE_FALLBACK = "Press %s to continue";

    private final TalkboxClientController controller;
    private final ClientPlatform platform;
    private final TalkboxKeyMappings keys;
    private final DrawListRenderer drawListRenderer;
    private final ThemeRenderer themeRenderer = new ThemeRenderer();
    private final MarkupText title;
    private final MarkupText subtitle;
    private final MarkupText line;
    private final DrawList drawList = new DrawList();
    private final SpeakerStyle style = new SpeakerStyle();
    private SpeakerDefinition speaker;
    private ThemeDefinition theme;
    private ColorResolver colors;

    public CinematicOverlay(TalkboxClientController controller, ClientPlatform platform, TalkboxKeyMappings keys,
            DrawListRenderer drawListRenderer, GlyphMetrics metrics) {
        this.controller = controller;
        this.platform = platform;
        this.keys = keys;
        this.drawListRenderer = drawListRenderer;
        this.title = new MarkupText(metrics, platform::playerName, () -> controller.preferences().cleanFont(),
                controller::defaultFrameOptions);
        this.subtitle = new MarkupText(metrics, platform::playerName, () -> controller.preferences().cleanFont(),
                controller::defaultFrameOptions);
        this.line = new MarkupText(metrics, platform::playerName, () -> controller.preferences().cleanFont(),
                controller::defaultFrameOptions);
    }

    public void render(GuiGraphics graphics, Font font, CinematicFrame frame) {
        if (!frame.active()) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int bar = Math.round(frame.letterbox() * height);
        if (bar > 0) {
            graphics.fill(0, 0, width, bar, UiColors.BLACK);
            graphics.fill(0, height - bar, width, height, UiColors.BLACK);
        }
        if (frame.line() != null) {
            renderLine(graphics, font, frame, width, height, bar);
        }
        if (frame.fadeAlpha() > 0f) {
            graphics.fill(0, 0, width, height, frame.fadeArgb());
        }
        if (frame.flashAlpha() > 0f) {
            graphics.fill(0, 0, width, height, frame.flashArgb());
        }
        if (frame.title() != null && frame.title().alpha() > 0f) {
            renderTitle(graphics, frame, width, height);
        }
        if (frame.skippable()) {
            renderSkip(graphics, font, frame, width, height, bar);
        }
        graphics.flush();
    }

    private void renderTitle(GuiGraphics graphics, CinematicFrame frame, int width, int height) {
        CinematicFrame.TitleCard card = frame.title();
        float titleWidth = width * TITLE_WIDTH_FRACTION / TITLE_SCALE;
        title.layout(card.title(), titleWidth, 1f, UiColors.WHITE, LayoutOptions.Alignment.CENTER, null);
        boolean hasSubtitle = card.subtitle() != null && !card.subtitle().isEmpty();
        float subtitleWidth = width * TITLE_WIDTH_FRACTION / SUBTITLE_SCALE;
        if (hasSubtitle) {
            subtitle.layout(card.subtitle(), subtitleWidth, 1f, UiColors.WHITE, LayoutOptions.Alignment.CENTER, null);
        }
        float total = title.height() * TITLE_SCALE + (hasSubtitle ? TITLE_GAP + subtitle.height() * SUBTITLE_SCALE : 0f);
        float top = (height - total) / 2f;
        if (controller.preferences().highContrast()) {
            graphics.fill(0, Math.round(top - TITLE_GAP), width, Math.round(top + total + TITLE_GAP), UiColors.fade(UiColors.BLACK, card.alpha()));
        }
        drawScaled(graphics, title, (width - titleWidth * TITLE_SCALE) / 2f, top, TITLE_SCALE, frame.timeMs(), card.alpha());
        if (hasSubtitle) {
            float subTop = top + title.height() * TITLE_SCALE + TITLE_GAP;
            drawScaled(graphics, subtitle, (width - subtitleWidth * SUBTITLE_SCALE) / 2f, subTop, SUBTITLE_SCALE, frame.timeMs(),
                    card.alpha());
        }
    }

    private void drawScaled(GuiGraphics graphics, MarkupText text, float x, float y, float scale, long timeMs, float alpha) {
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 0f);
        pose.scale(scale, scale, 1f);
        text.fill(drawList, timeMs);
        drawListRenderer.render(graphics, drawList, 0f, 0f, alpha);
        pose.popPose();
    }

    private void renderLine(GuiGraphics graphics, Font font, CinematicFrame frame, int width, int height, int bar) {
        CinematicFrame.SubtitleLine current = frame.line();
        resolveSpeaker(current.speaker());
        String markup = current.markup();
        if (current.translateKey() != null) {
            String translated = platform.translate(current.translateKey(), markup);
            markup = translated == null ? markup : translated;
        }
        long local = Math.max(0L, frame.timeMs() - current.shownAtMs());
        String name = speakerName();
        if (current.display() == LineDisplay.BOX) {
            renderBox(graphics, font, markup, name, current.awaitingInput(), local, width, height, bar);
        } else {
            renderSubtitle(graphics, font, markup, name, current.awaitingInput(), local, width, height, bar);
        }
    }

    private void renderSubtitle(GuiGraphics graphics, Font font, String markup, String name, boolean awaiting, long local, int width,
            int height, int bar) {
        float maxWidth = Math.min(MAX_SUBTITLE_WIDTH, width - MARGIN * 2f);
        line.layout(markup, maxWidth, 1f, UiColors.WHITE, LayoutOptions.Alignment.CENTER, colors, lineFont());
        boolean named = name != null && !name.isEmpty();
        int nameHeight = named ? font.lineHeight + SUBTITLE_PADDING : 0;
        int hintHeight = awaiting ? font.lineHeight + SUBTITLE_PADDING : 0;
        float textWidth = Math.max(line.width(), named ? font.width(name) : 0);
        float boxHeight = line.height() + nameHeight + hintHeight + SUBTITLE_PADDING * 2f;
        float bottom = height - Math.max(bar, MARGIN) - MARGIN;
        float top = bottom - boxHeight;
        float left = (width - textWidth) / 2f - SUBTITLE_PADDING * 2f;
        float right = (width + textWidth) / 2f + SUBTITLE_PADDING * 2f;
        graphics.fill(Math.round(left), Math.round(top), Math.round(right), Math.round(bottom),
                controller.preferences().highContrast() ? UiColors.BLACK : UiColors.SUBTITLE_BACKGROUND);
        float y = top + SUBTITLE_PADDING;
        if (named) {
            graphics.drawString(font, name, Math.round((width - font.width(name)) / 2f), Math.round(y), nameColor(), false);
            y += nameHeight;
        }
        line.fill(drawList, local);
        drawListRenderer.render(graphics, drawList, (width - maxWidth) / 2f, y, 1f);
        if (awaiting) {
            Component hint = Component.translatableWithFallback(CONTINUE_KEY, CONTINUE_FALLBACK, keys.advance().getTranslatedKeyMessage());
            graphics.drawString(font, hint, Math.round((width - font.width(hint)) / 2f), Math.round(y + line.height() + SUBTITLE_PADDING),
                    UiColors.SKIP_TEXT, false);
        }
    }

    private void renderBox(GuiGraphics graphics, Font font, String markup, String name, boolean awaiting, long local, int width,
            int height, int bar) {
        int boxWidth = theme.dialogueWidth(width - MARGIN * 2);
        Insets padding = theme.dialoguePadding(boxWidth);
        int textWidth = Math.max(1, boxWidth - padding.horizontal());
        line.layout(markup, textWidth, 1f, theme.textColor(), LayoutOptions.Alignment.LEFT, colors, lineFont());
        int boxHeight = Math.max((int) Math.ceil(line.height()), font.lineHeight * 2) + padding.vertical();
        int x = (width - boxWidth) / 2;
        int y = height - Math.max(bar, MARGIN) - MARGIN - boxHeight;
        themeRenderer.box(graphics, theme, x, y, boxWidth, boxHeight, 1f);
        themeRenderer.decoration(graphics, theme, x, y, boxWidth, boxHeight, 1f);
        if (name != null && !name.isEmpty()) {
            themeRenderer.namePlate(graphics, theme, font, name, nameColor(), x + MARGIN, y - ThemeRenderer.NAME_PLATE_HEIGHT + 3, 1f);
        }
        line.fill(drawList, local);
        drawListRenderer.render(graphics, drawList, x + padding.left(), y + padding.top(), 1f);
        if (awaiting) {
            Insets plain = theme.padding();
            float contentRight = x + boxWidth - (padding.right() - plain.right());
            float ix = IndicatorPlacement.left(contentRight, contentRight - plain.right() / 2f - ThemeRenderer.INDICATOR_SIZE,
                    theme.box().slices().right(), ThemeRenderer.INDICATOR_SIZE);
            float iy = IndicatorPlacement.top(y + boxHeight, y + boxHeight - padding.bottom() / 2f - ThemeRenderer.INDICATOR_SIZE,
                    theme.box().bottomFrame(), ThemeRenderer.INDICATOR_SIZE);
            themeRenderer.continueIndicator(graphics, theme, ix, iy, local, controller.defaultFrameOptions().accessibility(), 1f);
        }
    }

    private void renderSkip(GuiGraphics graphics, Font font, CinematicFrame frame, int width, int height, int bar) {
        Component hint = Component.translatableWithFallback(SKIP_KEY, SKIP_FALLBACK, keys.skipKeyName());
        float alpha = frame.skipProgress() > 0f ? 1f : SKIP_IDLE_ALPHA;
        int blockWidth = Math.max(font.width(hint), SKIP_BAR_WIDTH);
        int blockHeight = font.lineHeight + SKIP_GAP + SKIP_BAR_HEIGHT;
        int x = width - MARGIN - blockWidth;
        int y = bar >= blockHeight + SKIP_GAP * 2 ? height - (bar + blockHeight) / 2 : height - Math.max(bar, MARGIN) - blockHeight - SKIP_GAP;
        graphics.drawString(font, hint, x + blockWidth - font.width(hint), y, UiColors.fade(UiColors.SKIP_TEXT, alpha), false);
        int barY = y + font.lineHeight + SKIP_GAP;
        int barX = x + blockWidth - SKIP_BAR_WIDTH;
        graphics.fill(barX, barY, barX + SKIP_BAR_WIDTH, barY + SKIP_BAR_HEIGHT, UiColors.fade(UiColors.SKIP_TRACK, alpha));
        int filled = Math.round(SKIP_BAR_WIDTH * Math.max(0f, Math.min(1f, frame.skipProgress())));
        if (filled > 0) {
            graphics.fill(barX, barY, barX + filled, barY + SKIP_BAR_HEIGHT, UiColors.SKIP_FILL);
        }
    }

    private void resolveSpeaker(TbId id) {
        if (style.update(controller.content(), id, controller.serverSettings().defaultTheme())) {
            speaker = style.speaker();
            theme = style.theme();
            colors = style.colors();
        }
    }

    private String speakerName() {
        TextSource source = speaker.displayName();
        if (source instanceof TextSource.Literal literal) {
            return literal.text();
        }
        if (source instanceof TextSource.Translated translated) {
            String fallback = translated.fallback() == null ? translated.key() : translated.fallback();
            String value = platform.translate(translated.key(), fallback);
            return value == null ? fallback : value;
        }
        return "";
    }

    private TbId lineFont() {
        if (speaker == null || speaker.font() == null || controller.preferences().cleanFont()) {
            return null;
        }
        return speaker.font();
    }

    private int nameColor() {
        return controller.defaultFrameOptions().accessibility().color(speaker.nameColorOr(colors, theme.nameColor()));
    }

    public void clear() {
        style.clear();
        speaker = null;
    }
}
