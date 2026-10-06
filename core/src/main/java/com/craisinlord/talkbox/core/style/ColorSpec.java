package com.craisinlord.talkbox.core.style;

import java.util.Locale;
import java.util.Objects;

public record ColorSpec(String value) {
    public ColorSpec {
        Objects.requireNonNull(value, "value");
        if (!isValid(value)) {
            throw new IllegalArgumentException("Invalid color '" + value + "'");
        }
    }

    public static boolean isValid(String value) {
        if (value == null) {
            return false;
        }
        if (ColorCodec.looksLikeHex(value)) {
            return ColorCodec.parseHex(value).isPresent();
        }
        return Palette.isValidToken(value.toLowerCase(Locale.ROOT));
    }

    public int resolve(ColorResolver resolver, int fallback) {
        return resolver.resolveOr(value, fallback);
    }

    public boolean isLiteral() {
        return ColorCodec.looksLikeHex(value) || MinecraftColors.byName(value).isPresent();
    }
}
