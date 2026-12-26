package com.craisinlord.talkbox.core.style;

import java.util.Locale;
import java.util.Objects;
import java.util.OptionalInt;

public final class ColorResolver {
    public static final ColorResolver DEFAULT = new ColorResolver(Palette.EMPTY, Palette.EMPTY);

    private final Palette speakerPalette;
    private final Palette themePalette;

    public ColorResolver(Palette speakerPalette, Palette themePalette) {
        this.speakerPalette = Objects.requireNonNull(speakerPalette, "speakerPalette");
        this.themePalette = Objects.requireNonNull(themePalette, "themePalette");
    }

    public static ColorResolver of(SpeakerDefinition speaker, ThemeDefinition theme) {
        return new ColorResolver(
                speaker == null ? Palette.EMPTY : speaker.palette(),
                theme == null ? Palette.EMPTY : theme.palette());
    }

    public OptionalInt resolve(String spec) {
        if (spec == null) {
            return OptionalInt.empty();
        }
        String value = spec.trim();
        if (value.isEmpty()) {
            return OptionalInt.empty();
        }
        if (ColorCodec.looksLikeHex(value)) {
            return ColorCodec.parseHex(value);
        }
        String token = value.toLowerCase(Locale.ROOT);
        OptionalInt fromSpeaker = speakerPalette.find(token);
        if (fromSpeaker.isPresent()) {
            return fromSpeaker;
        }
        OptionalInt fromTheme = themePalette.find(token);
        if (fromTheme.isPresent()) {
            return fromTheme;
        }
        return MinecraftColors.byName(value);
    }

    public int resolveOr(String spec, int fallback) {
        OptionalInt color = resolve(spec);
        return color.isPresent() ? color.getAsInt() : fallback;
    }

    public Palette speakerPalette() {
        return speakerPalette;
    }

    public Palette themePalette() {
        return themePalette;
    }
}
