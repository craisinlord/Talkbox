package com.craisinlord.talkbox.core.markup;

import java.util.Objects;

public final class MarkupParser {
    private static final MarkupParser STRICT = new MarkupParser(MarkupMode.STRICT, TagLookup.registry());
    private static final MarkupParser LENIENT = new MarkupParser(MarkupMode.LENIENT, TagLookup.registry());

    private final MarkupMode mode;
    private final TagLookup tags;

    public MarkupParser(MarkupMode mode, TagLookup tags) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.tags = Objects.requireNonNull(tags, "tags");
    }

    public static MarkupParser strict() {
        return STRICT;
    }

    public static MarkupParser lenient() {
        return LENIENT;
    }

    public static MarkupParser of(MarkupMode mode) {
        return mode == MarkupMode.STRICT ? STRICT : LENIENT;
    }

    public MarkupMode mode() {
        return mode;
    }

    public MarkupResult parse(String source) {
        Objects.requireNonNull(source, "source");
        return new ParseRun(source, mode, tags, null).run();
    }

    public MarkupResult parse(String source, SubstitutionResolver resolver) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(resolver, "resolver");
        return new ParseRun(source, mode, tags, resolver).run();
    }

    public static String escape(String literal) {
        Objects.requireNonNull(literal, "literal");
        StringBuilder escaped = null;
        for (int i = 0; i < literal.length(); i++) {
            char c = literal.charAt(i);
            if (c == '[' || c == ']' || c == '\\') {
                if (escaped == null) {
                    escaped = new StringBuilder(literal.length() + 8).append(literal, 0, i);
                }
                escaped.append('\\');
            }
            if (escaped != null) {
                escaped.append(c);
            }
        }
        return escaped == null ? literal : escaped.toString();
    }
}
