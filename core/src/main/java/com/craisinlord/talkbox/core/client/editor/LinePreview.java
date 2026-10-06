package com.craisinlord.talkbox.core.client.editor;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.present.draw.DialogueFrameRenderer;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.draw.FrameOptions;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.effect.ColorMath;
import com.craisinlord.talkbox.core.present.effect.RevealTimes;
import com.craisinlord.talkbox.core.present.layout.GlyphMetrics;
import com.craisinlord.talkbox.core.present.layout.LayoutOptions;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.present.layout.TextLayouter;
import com.craisinlord.talkbox.core.style.ColorResolver;
import com.craisinlord.talkbox.core.style.SpeakerDefinition;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;
import com.craisinlord.talkbox.core.typewriter.RevealSchedule;
import com.craisinlord.talkbox.core.typewriter.TypewriterSettings;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BinaryOperator;
import java.util.function.Supplier;

public final class LinePreview {
    private static final long NOT_STARTED = Long.MIN_VALUE;
    private static final String TIER_KEY = "talkbox.tier.friend";
    private static final String TIER = "Friend";

    private final TalkboxClientController controller;
    private final GlyphMetrics metrics;
    private final Supplier<String> playerName;
    private final BinaryOperator<String> translator;
    private String source;
    private TbId speakerId;
    private RevealSchedule schedule;
    private TextLayout layout;
    private LayoutOptions layoutOptions;
    private ThemeDefinition layoutTheme;
    private long startMs = NOT_STARTED;
    private EditorOpened.Field field;

    public LinePreview(TalkboxClientController controller, GlyphMetrics metrics, Supplier<String> playerName, BinaryOperator<String> translator) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.playerName = Objects.requireNonNull(playerName, "playerName");
        this.translator = Objects.requireNonNull(translator, "translator");
    }

    public void replay() {
        startMs = NOT_STARTED;
    }

    public TbId show(Optional<EditorOpened.Field> shown) {
        field = shown.orElse(null);
        return field == null ? ClientContentStore.FALLBACK_SPEAKER_ID : field.speaker();
    }

    public SpeakerDefinition speaker(TbId id) {
        return controller.content().findSpeaker(id).orElseGet(() -> ClientContentStore.fallbackSpeaker(id));
    }

    public ThemeDefinition theme(TbId id) {
        return controller.content().theme(speaker(id).theme(), controller.serverSettings().defaultTheme());
    }

    public String name(TbId id) {
        if (ClientContentStore.PLAYER_SPEAKER_ID.equals(id)) {
            return playerName.get();
        }
        if (field != null && field.speaker().equals(id) && !(field.speakerName().isEmpty() && field.speakerNameKey() == null)) {
            return Localized.resolve(translator, field.speakerNameKey(), field.speakerName());
        }
        TextSource name = speaker(id).displayName();
        if (name instanceof TextSource.Translated translated) {
            String fallback = translated.fallback() == null ? translated.key() : translated.fallback();
            String value = translator.apply(translated.key(), fallback);
            return value == null ? fallback : value;
        }
        String literal = ((TextSource.Literal) name).text();
        return literal.isEmpty() ? id.path() : literal;
    }

    public int nameColor(TbId id) {
        ThemeDefinition theme = theme(id);
        int color = speaker(id).nameColorOr(ColorResolver.of(speaker(id), theme), theme.nameColor());
        return controller.preferences().highContrast() ? ColorMath.highContrast(color) : color;
    }

    public float textHeight() {
        return layout == null ? 0f : layout.height();
    }

    public void fill(DrawList out, String markup, TbId speaker, float width, long now) {
        ClientPreferences prefs = controller.preferences();
        if (!markup.equals(source) || !speaker.equals(speakerId) || schedule == null) {
            source = markup;
            boolean other = !speaker.equals(speakerId);
            speakerId = speaker;
            StyledText text = MarkupParser.lenient().parse(markup, event -> sample(event, speaker)).text();
            TypewriterSettings typing = TypewriterSettings.DEFAULT.withCharsPerSecond(
                    speaker(speaker).textSpeedOr((float) TypewriterSettings.DEFAULT_CHARS_PER_SECOND));
            schedule = RevealSchedule.compute(text, typing);
            layout = null;
            if (other) {
                startMs = NOT_STARTED;
            } else if (startMs != NOT_STARTED) {
                startMs = now - schedule.totalDurationMs();
            }
        }
        ThemeDefinition theme = theme(speaker);
        SpeakerDefinition definition = speaker(speaker);
        float scale = (float) prefs.textScale();
        TbId font = definition.font() == null || prefs.cleanFont() ? LayoutOptions.MINECRAFT_DEFAULT_FONT : definition.font();
        LayoutOptions wanted = new LayoutOptions(Math.max(1f, width), LayoutOptions.Alignment.LEFT, theme.textColor(), font, 0f, scale, !prefs.cleanFont());
        if (layout == null || !wanted.equals(layoutOptions) || theme != layoutTheme) {
            layout = TextLayouter.layout(schedule.text(), wanted, ColorResolver.of(definition, theme), metrics);
            layoutOptions = wanted;
            layoutTheme = theme;
        }
        if (startMs == NOT_STARTED) {
            startMs = now;
        }
        int time = (int) Math.max(0L, Math.min(Integer.MAX_VALUE, now - startMs));
        boolean instant = controller.serverSettings().effectiveTextSpeed(prefs.textSpeed()).isInstant();
        int revealed = instant ? schedule.length() : schedule.revealedCountAt(time);
        FrameOptions options = FrameOptions.DEFAULT.withAccessibility(new AccessibilitySettings(prefs.reduceMotion(), 1f, prefs.highContrast(), scale));
        RevealSchedule current = schedule;
        DialogueFrameRenderer.fill(out, layout, revealed, time,
                index -> !instant && index >= 0 && index < current.length() ? current.revealTimeMs(index) : RevealTimes.ALREADY_REVEALED, options);
    }

    private String sample(StyledText.Event event, TbId speaker) {
        return switch (event.tag()) {
            case "player" -> playerName.get();
            case "npc" -> name(speaker);
            case "var" -> event.attributes().getOrDefault("default", event.value() == null ? "" : event.value());
            case "affinity", "reputation" -> "0";
            case "affinity_tier", "reputation_tier" -> Localized.resolve(translator, TIER_KEY, TIER);
            default -> null;
        };
    }
}
