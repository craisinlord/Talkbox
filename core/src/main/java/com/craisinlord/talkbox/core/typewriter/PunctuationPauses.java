package com.craisinlord.talkbox.core.typewriter;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public record PunctuationPauses(int mediumMs, int longMs, int longerMs, Set<String> abbreviations) {
    public static final Set<String> DEFAULT_ABBREVIATIONS = Set.of(
            "mr", "mrs", "ms", "dr", "st", "jr", "sr", "vs", "etc", "e.g", "i.e", "prof", "mt", "approx");
    public static final PunctuationPauses DEFAULT = new PunctuationPauses(120, 280, 450, DEFAULT_ABBREVIATIONS);
    public static final PunctuationPauses NONE = new PunctuationPauses(0, 0, 0, DEFAULT_ABBREVIATIONS);

    public PunctuationPauses {
        if (mediumMs < 0 || longMs < 0 || longerMs < 0) {
            throw new IllegalArgumentException("Punctuation pauses cannot be negative");
        }
        Set<String> normalized = new HashSet<>();
        for (String abbreviation : abbreviations) {
            String lower = abbreviation.toLowerCase(Locale.ROOT);
            normalized.add(lower.endsWith(".") ? lower.substring(0, lower.length() - 1) : lower);
        }
        abbreviations = Set.copyOf(normalized);
    }

    public PunctuationPauses withAbbreviations(Set<String> replacement) {
        return new PunctuationPauses(mediumMs, longMs, longerMs, replacement);
    }

    public int millisFor(PunctuationClass punctuationClass) {
        switch (punctuationClass) {
            case MEDIUM:
                return mediumMs;
            case LONG:
                return longMs;
            case LONGER:
                return longerMs;
            default:
                return 0;
        }
    }

    public boolean isAbbreviation(String word) {
        return abbreviations.contains(word.toLowerCase(Locale.ROOT));
    }
}
