package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.text.StyledText;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class MarkupSubstitution {
    private static final int NOT_A_TAG = -1;

    private MarkupSubstitution() {}

    public static String apply(String source, SubstitutionResolver resolver) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(resolver, "resolver");
        if (source.indexOf('[') < 0) {
            return source;
        }
        Set<String> names = MarkupTags.substitutionTags();
        StringBuilder out = new StringBuilder(source.length() + 16);
        int length = source.length();
        int i = 0;
        while (i < length) {
            char c = source.charAt(i);
            if (c == '\\' && i + 1 < length && isEscapable(source.charAt(i + 1))) {
                out.append(c).append(source.charAt(i + 1));
                i += 2;
                continue;
            }
            if (c == '[') {
                int close = findTagEnd(source, i);
                if (close != NOT_A_TAG) {
                    String tag = source.substring(i, close + 1);
                    String replacement = isCandidate(tag, names) ? resolve(tag, resolver) : null;
                    out.append(replacement == null ? tag : MarkupParser.escape(replacement));
                    i = close + 1;
                    continue;
                }
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    private static String resolve(String tag, SubstitutionResolver resolver) {
        String[] captured = new String[1];
        boolean[] called = new boolean[1];
        MarkupResult result = MarkupParser.strict().parse(tag, (StyledText.Event event) -> {
            called[0] = true;
            captured[0] = resolver.resolve(event);
            return captured[0];
        });
        if (!called[0] || result.hasErrors()) {
            return null;
        }
        return captured[0];
    }

    private static boolean isCandidate(String tag, Set<String> names) {
        String body = tag.substring(1, tag.length() - 1).strip();
        if (!body.endsWith("/")) {
            return false;
        }
        int end = 0;
        while (end < body.length() && (Character.isLetterOrDigit(body.charAt(end)) || body.charAt(end) == '_' || body.charAt(end) == '-'
                || body.charAt(end) == ':')) {
            end++;
        }
        return end > 0 && names.contains(body.substring(0, end).toLowerCase(Locale.ROOT));
    }

    private static int findTagEnd(String source, int openBracket) {
        boolean quoted = false;
        for (int i = openBracket + 1; i < source.length(); i++) {
            char c = source.charAt(i);
            if (quoted) {
                if (c == '\\' && i + 1 < source.length()) {
                    i++;
                } else if (c == '"') {
                    quoted = false;
                } else if (c == '\n') {
                    return NOT_A_TAG;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ']') {
                return i;
            } else if (c == '[' || c == '\n') {
                return NOT_A_TAG;
            }
        }
        return NOT_A_TAG;
    }

    private static boolean isEscapable(char c) {
        return c == '[' || c == ']' || c == '\\';
    }
}
