package com.craisinlord.talkbox.core.markup;

import java.util.Locale;
import java.util.OptionalDouble;

public record PauseValues(double shortSeconds, double mediumSeconds, double longSeconds) {
    public static final PauseValues DEFAULT = new PauseValues(0.25, 0.5, 1.0);
    public static final double MAX_SECONDS = 60.0;

    public PauseValues {
        requireValid("short", shortSeconds);
        requireValid("medium", mediumSeconds);
        requireValid("long", longSeconds);
    }

    public OptionalDouble seconds(String value) {
        if (value == null) {
            return OptionalDouble.empty();
        }
        switch (value.toLowerCase(Locale.ROOT)) {
            case "short":
                return OptionalDouble.of(shortSeconds);
            case "medium":
                return OptionalDouble.of(mediumSeconds);
            case "long":
                return OptionalDouble.of(longSeconds);
            default:
                OptionalDouble number = MarkupValues.number(value);
                if (number.isPresent() && number.getAsDouble() >= 0 && number.getAsDouble() <= MAX_SECONDS) {
                    return number;
                }
                return OptionalDouble.empty();
        }
    }

    public static boolean isPauseValue(String value) {
        return DEFAULT.seconds(value).isPresent();
    }

    private static void requireValid(String name, double seconds) {
        if (!(seconds >= 0 && seconds <= MAX_SECONDS)) {
            throw new IllegalArgumentException("Pause '" + name + "' must be within 0.." + MAX_SECONDS + " seconds, got " + seconds);
        }
    }
}
