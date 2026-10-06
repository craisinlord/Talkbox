package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.config.TextSpeed;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.present.draw.DialogueFrameRenderer;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.present.layout.TextLayouter;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.TypewriterSettings;
import java.util.Objects;

public final class SettingsPreview {
    public static final String SAMPLE_KEY = "talkbox.settings.preview.sample";
    public static final String SAMPLE = "Well met, traveler! The [wave]river[/wave] runs calm today, but a [shake]storm[/shake] is coming.";
    public static final int LOOP_PAUSE_MS = 2500;
    private static final long NOT_STARTED = Long.MIN_VALUE;

    private final GlyphMetrics metrics;
    private String source;
    private TextSpeed speed;
    private RevealSchedule schedule;
    private long startMs = NOT_STARTED;
    private TextLayout layout;
    private LayoutOptions layoutOptions;
    private ThemeDefinition layoutTheme;

    public SettingsPreview(GlyphMetrics metrics) {
        this.metrics = Objects.requireNonNull(metrics, "metrics");
    }

    public static TypewriterSettings typewriter(TextSpeed effective) {
        TypewriterSettings base = TypewriterSettings.DEFAULT;
        if (effective.isInstant()) {
            return base.instant();
        }
        return base.withSpeedMultiplier(effective.charsPerSecond() / (double) TextSpeed.NORMAL.charsPerSecond());
    }

    public void restart() {
        startMs = NOT_STARTED;
    }

    public float textHeight() {
        return layout == null ? 0f : layout.height();
    }

    public int revealedCount(long nowMs) {
        return schedule == null ? 0 : schedule.revealedCountAt(elapsed(nowMs));
    }

    public void fill(DrawList out, String markup, ClientPreferences prefs, SyncedServerSettings server, ThemeDefinition theme,
            float width, long nowMs) {
        Objects.requireNonNull(out, "out");
        Objects.requireNonNull(prefs, "prefs");
        Objects.requireNonNull(server, "server");
        Objects.requireNonNull(theme, "theme");
        String text = markup == null || markup.isEmpty() ? SAMPLE : markup;
        TextSpeed effective = server.effectiveTextSpeed(prefs.textSpeed());
        if (!text.equals(source) || effective != speed || schedule == null) {
            source = text;
            speed = effective;
            schedule = RevealSchedule.compute(MarkupParser.lenient().parse(text).text(), typewriter(effective));
            layout = null;
            startMs = NOT_STARTED;
        }
        float scale = (float) prefs.textScale();
        float clampedWidth = Math.max(1f, width);
        LayoutOptions wanted = new LayoutOptions(clampedWidth, LayoutOptions.Alignment.LEFT, theme.textColor(),
                LayoutOptions.MINECRAFT_DEFAULT_FONT, 0f, scale, !prefs.cleanFont());
        if (layout == null || !wanted.equals(layoutOptions) || theme != layoutTheme) {
            layout = TextLayouter.layout(schedule.text(), wanted, ColorResolver.of(null, theme), metrics);
            layoutOptions = wanted;
            layoutTheme = theme;
        }
        if (startMs == NOT_STARTED) {
            startMs = nowMs;
        }
        int time = elapsed(nowMs);
        if (time > schedule.totalDurationMs() + LOOP_PAUSE_MS) {
            startMs = nowMs;
            time = 0;
        }
        AccessibilitySettings accessibility = new AccessibilitySettings(prefs.reduceMotion(), 1f, prefs.highContrast(), scale);
        FrameOptions options = FrameOptions.DEFAULT.withAccessibility(accessibility);
        RevealSchedule current = schedule;
        DialogueFrameRenderer.fill(out, layout, current.revealedCountAt(time), time,
                index -> index >= 0 && index < current.length() ? current.revealTimeMs(index) : RevealTimes.ALREADY_REVEALED, options);
    }

    private int elapsed(long nowMs) {
        if (startMs == NOT_STARTED) {
            return 0;
        }
        return (int) Math.max(0L, Math.min(Integer.MAX_VALUE, nowMs - startMs));
    }
}
