package com.craisinlord.talkbox.core.authoring;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record AuthoringArgs(String scope, String format) {
    public static AuthoringArgs parse(String text, List<String> formats) {
        List<String> tokens = new ArrayList<>();
        if (text != null) {
            for (String token : text.strip().split("\\s+")) {
                if (!token.isEmpty()) {
                    tokens.add(token);
                }
            }
        }
        if (tokens.isEmpty()) {
            return new AuthoringArgs(null, null);
        }
        String last = tokens.get(tokens.size() - 1);
        boolean endsWithFormat = formats.contains(last.toLowerCase(Locale.ROOT));
        if (tokens.size() == 1) {
            return endsWithFormat ? new AuthoringArgs(null, last) : new AuthoringArgs(last, null);
        }
        if (tokens.size() == 2) {
            return new AuthoringArgs(tokens.get(0), last);
        }
        throw new IllegalArgumentException("Expected [<namespace or dialogue id>] [" + String.join("|", formats) + "], got '" + text.strip() + "'");
    }

    public static List<String> suggestions(String typed, List<String> scopes, List<String> formats) {
        String text = typed == null ? "" : typed;
        List<String> result = new ArrayList<>();
        int space = text.lastIndexOf(' ');
        if (space < 0) {
            result.addAll(scopes);
            result.addAll(formats);
        } else {
            String head = text.substring(0, space + 1);
            for (String format : formats) {
                result.add(head + format);
            }
        }
        return result;
    }
}
