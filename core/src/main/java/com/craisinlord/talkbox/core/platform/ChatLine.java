package com.craisinlord.talkbox.core.platform;

import java.util.Objects;

public record ChatLine(String text, Tone tone, String clipboard, String hover) {
    public enum Tone { INFO, SUCCESS, WARNING, ERROR }

    public ChatLine {
        Objects.requireNonNull(text, "text");
        tone = tone == null ? Tone.INFO : tone;
        clipboard = clipboard == null || clipboard.isEmpty() ? null : clipboard;
        hover = hover == null || hover.isEmpty() ? null : hover;
    }

    public static ChatLine of(String text, Tone tone) {
        return new ChatLine(text, tone, null, null);
    }

    public boolean copyable() {
        return clipboard != null;
    }
}
