package com.craisinlord.talkbox.core.bark.client;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.client.content.SpeakerStyle;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.present.layout.TextLayouter;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.typewriter.BlipSchedule;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.ScheduleCursor;
import com.craisinlord.talkbox.core.typewriter.ScheduleListener;

public final class ClientBark {
    private static final float WIDTH_EPSILON = 0.01f;

    private final BarkShow show;
    private final RevealSchedule schedule;
    private final BlipSchedule blips;
    private final ScheduleCursor cursor;
    private final SpeakerStyle style;
    private final float textScale;
    private final boolean inlineFonts;
    private final long startMs;
    private final long endMs;
    private final long seed;
    private final RevealTimes revealTimes;
    private TextLayout layout;
    private GlyphMetrics layoutMetrics;
    private float layoutWidth = -1f;
    private int layoutBuilds;

    ClientBark(BarkShow show, RevealSchedule schedule, BlipSchedule blips, SpeakerStyle style, float textScale, boolean inlineFonts, long startMs, long endMs) {
        this.show = show;
        this.schedule = schedule;
        this.blips = blips;
        this.cursor = schedule.cursor(blips);
        this.style = style;
        this.textScale = textScale;
        this.inlineFonts = inlineFonts;
        this.startMs = startMs;
        this.endMs = endMs;
        this.seed = show.barkRef().hashCode() * 31L + startMs;
        this.revealTimes = index -> index >= 0 && index < schedule.length()
                ? schedule.revealTimeMs(index)
                : RevealTimes.ALREADY_REVEALED;
    }

    public BarkShow show() {
        return show;
    }

    public RevealSchedule schedule() {
        return schedule;
    }

    public BlipSchedule blips() {
        return blips;
    }

    public long startMs() {
        return startMs;
    }

    public long endMs() {
        return endMs;
    }

    public long seed() {
        return seed;
    }

    public float textScale() {
        return textScale;
    }

    public TbId font() {
        return style.speaker().font() != null && inlineFonts ? style.speaker().font() : LayoutOptions.MINECRAFT_DEFAULT_FONT;
    }

    public int textColor() {
        return style.theme().textColor();
    }

    public float backgroundOpacity() {
        return style.theme().boxOpacity();
    }

    public ThemeDefinition theme() {
        return style.theme();
    }

    void restyle(ClientContentStore content, TbId defaultTheme) {
        if (style.update(content, show.speakerId(), defaultTheme)) {
            layout = null;
        }
    }

    public int layoutBuilds() {
        return layoutBuilds;
    }

    public int elapsedMs(long nowMs) {
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, nowMs - startMs));
    }

    public boolean isExpired(long nowMs) {
        return nowMs >= endMs;
    }

    public int revealedCount(long nowMs) {
        return schedule.revealedCountAt(elapsedMs(nowMs));
    }

    public boolean isTypingComplete(long nowMs) {
        return schedule.isCompleteAt(elapsedMs(nowMs));
    }

    RevealTimes revealTimes() {
        return revealTimes;
    }

    void advance(long nowMs, ScheduleListener listener) {
        cursor.advanceTo(elapsedMs(nowMs), listener);
    }

    TextLayout layout(float maxWidth, GlyphMetrics metrics) {
        if (layout != null && metrics == layoutMetrics && maxWidth == layoutWidth) {
            return layout;
        }
        LayoutOptions left = new LayoutOptions(maxWidth, LayoutOptions.Alignment.LEFT, textColor(), font(), 0f, textScale,
                inlineFonts);
        TextLayout measured = TextLayouter.layout(schedule.text(), left, style.colors(), metrics);
        if (measured.lineCount() > 1) {
            LayoutOptions centered = new LayoutOptions(measured.width() + WIDTH_EPSILON, LayoutOptions.Alignment.CENTER,
                    textColor(), font(), 0f, textScale, inlineFonts);
            TextLayout aligned = TextLayouter.layout(schedule.text(), centered, style.colors(), metrics);
            measured = aligned.lineCount() == measured.lineCount() ? aligned : measured;
        }
        layout = measured;
        layoutMetrics = metrics;
        layoutWidth = maxWidth;
        layoutBuilds++;
        return layout;
    }
}
