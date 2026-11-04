package com.craisinlord.talkbox.core.editor.json;

import java.util.HashMap;
import java.util.Map;

public record JsonStyle(String indent, String newline, boolean minified) {
    public static final int MAX_COLUMNS = 140;
    private static final String DEFAULT_INDENT = "  ";

    public static JsonStyle detect(String text, JsonSpans.Span root) {
        int crlf = 0;
        int lf = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                if (i > 0 && text.charAt(i - 1) == '\r') {
                    crlf++;
                } else {
                    lf++;
                }
            }
        }
        Map<String, Integer> votes = new HashMap<>();
        int[] colons = new int[2];
        collect(text, root, votes, colons);
        String indent = votes.entrySet().stream()
                .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                .map(Map.Entry::getKey).orElse(DEFAULT_INDENT);
        return new JsonStyle(indent, crlf > lf ? "\r\n" : "\n", colons[0] > 0 && colons[1] == 0 && crlf + lf <= 1);
    }

    private static void collect(String text, JsonSpans.Span span, Map<String, Integer> votes, int[] colons) {
        for (JsonSpans.Member member : span.members()) {
            colons[member.value().start() - member.keyEnd() > 1 ? 1 : 0]++;
            collect(text, member.value(), votes, colons);
        }
        for (JsonSpans.Span item : span.items()) {
            collect(text, item, votes, colons);
        }
        if (span.isContainer() && span.size() > 0) {
            int child = span.childStart(0);
            if (text.substring(span.start(), child).indexOf('\n') >= 0) {
                String outer = lineIndent(text, span.start());
                String inner = lineIndent(text, child);
                if (inner.length() > outer.length() && inner.startsWith(outer)) {
                    votes.merge(inner.substring(outer.length()), 1, Integer::sum);
                }
            }
        }
    }

    static String lineIndent(String text, int offset) {
        int start = lineStart(text, offset);
        int end = start;
        while (end < offset && (text.charAt(end) == ' ' || text.charAt(end) == '\t')) {
            end++;
        }
        return text.substring(start, end);
    }

    static int column(String text, int offset) {
        return offset - lineStart(text, offset);
    }

    private static int lineStart(String text, int offset) {
        int start = text.lastIndexOf('\n', offset - 1) + 1;
        return start == 0 && offset > 0 && text.charAt(0) == JsonSpans.BOM ? 1 : start;
    }
}
