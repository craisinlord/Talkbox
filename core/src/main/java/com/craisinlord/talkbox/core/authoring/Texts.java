package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.text.StyledText;

public final class Texts {
    private Texts() {}

    public static String raw(TextSource text) {
        if (text instanceof TextSource.Literal literal) {
            return literal.text();
        }
        if (text instanceof TextSource.Translated translated) {
            return translated.fallback() == null ? "" : translated.fallback();
        }
        return "";
    }

    public static String translateKey(TextSource text) {
        return text instanceof TextSource.Translated translated ? translated.key() : "";
    }

    public static String plain(String markup) {
        if (markup == null || markup.isEmpty()) {
            return "";
        }
        try {
            return MarkupParser.lenient().parse(markup, Texts::placeholder).text().text();
        } catch (RuntimeException e) {
            return markup;
        }
    }

    public static String plain(TextSource text) {
        String raw = raw(text);
        if (raw.isEmpty() && text instanceof TextSource.Translated translated) {
            return "{" + translated.key() + "}";
        }
        return plain(raw);
    }

    public static int words(String plain) {
        int count = 0;
        boolean inWord = false;
        for (int i = 0; i < plain.length(); i++) {
            char c = plain.charAt(i);
            boolean wordChar = Character.isLetterOrDigit(c) || c == '\'' && inWord;
            if (wordChar && !inWord) {
                count++;
            }
            inWord = wordChar;
        }
        return count;
    }

    public static String condition(Condition condition) {
        if (condition == null || condition == Condition.ALWAYS) {
            return "";
        }
        try {
            String described = condition.describe();
            return described == null ? "" : described;
        } catch (RuntimeException e) {
            return condition.getClass().getSimpleName();
        }
    }

    public static String shorten(String text, int max) {
        String flat = text.replace('\r', ' ').replace('\n', ' ').strip();
        if (flat.length() <= max) {
            return flat;
        }
        return flat.substring(0, Math.max(0, max - 1)).stripTrailing() + "…";
    }

    private static String placeholder(StyledText.Event event) {
        String value = event.value();
        return "{" + event.tag() + (value == null || value.isEmpty() ? "" : "=" + value) + "}";
    }
}
