package com.craisinlord.talkbox.core.editor.json;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class JsonSpans {
    public static final int MAX_DEPTH = 64;
    static final char BOM = '﻿';

    public enum Kind { OBJECT, ARRAY, STRING, LITERAL }

    public record Member(String key, int keyStart, int keyEnd, Span value) {
        public int start() {
            return keyStart;
        }

        public int end() {
            return value.end();
        }
    }

    public record Span(Kind kind, int start, int end, String string, List<Member> members, List<Span> items, boolean duplicateKeys) {
        public Span {
            members = List.copyOf(members);
            items = List.copyOf(items);
        }

        public int size() {
            return kind == Kind.OBJECT ? members.size() : items.size();
        }

        public boolean isContainer() {
            return kind == Kind.OBJECT || kind == Kind.ARRAY;
        }

        public Optional<Span> member(String key) {
            int index = indexOf(key);
            return index < 0 ? Optional.empty() : Optional.of(members.get(index).value());
        }

        public int indexOf(String key) {
            for (int i = 0; i < members.size(); i++) {
                if (members.get(i).key().equals(key)) {
                    return i;
                }
            }
            return -1;
        }

        int childStart(int index) {
            return kind == Kind.OBJECT ? members.get(index).start() : items.get(index).start();
        }

        int childEnd(int index) {
            return kind == Kind.OBJECT ? members.get(index).end() : items.get(index).end();
        }
    }

    private final String text;
    private int pos;

    private JsonSpans(String text) {
        this.text = text;
    }

    public static Span parse(String text) throws JsonEditException {
        JsonSpans parser = new JsonSpans(text);
        if (!text.isEmpty() && text.charAt(0) == BOM) {
            parser.pos = 1;
        }
        parser.skip();
        Span root = parser.value(1);
        parser.skip();
        if (parser.pos < text.length()) {
            throw parser.fail("unexpected text after the end");
        }
        return root;
    }

    public static Span resolve(Span root, JsonPath path) throws JsonEditException {
        Span span = root;
        for (JsonPath.Step step : path.steps()) {
            if (step instanceof JsonPath.Key key) {
                if (span.kind() != Kind.OBJECT) {
                    throw new JsonEditException("Nothing at " + path);
                }
                if (span.duplicateKeys()) {
                    throw new JsonEditException("A key appears twice on the way to " + path);
                }
                span = span.member(key.name()).orElseThrow(() -> new JsonEditException("Nothing at " + path));
            } else {
                int index = ((JsonPath.Index) step).index();
                if (span.kind() != Kind.ARRAY || index >= span.items().size()) {
                    throw new JsonEditException("Nothing at " + path);
                }
                span = span.items().get(index);
            }
        }
        return span;
    }

    private Span value(int depth) throws JsonEditException {
        if (depth > MAX_DEPTH) {
            throw fail("nested deeper than " + MAX_DEPTH);
        }
        if (pos >= text.length()) {
            throw fail("unexpected end");
        }
        char c = text.charAt(pos);
        if (c == '{') {
            return object(depth);
        }
        if (c == '[') {
            return array(depth);
        }
        if (c == '"') {
            int start = pos;
            String string = string();
            return new Span(Kind.STRING, start, pos, string, List.of(), List.of(), false);
        }
        return literal();
    }

    private Span object(int depth) throws JsonEditException {
        int start = pos++;
        List<Member> members = new ArrayList<>();
        Set<String> keys = new HashSet<>();
        boolean duplicates = false;
        skip();
        if (take('}')) {
            return new Span(Kind.OBJECT, start, pos, null, members, List.of(), false);
        }
        while (true) {
            skip();
            if (pos >= text.length() || text.charAt(pos) != '"') {
                throw fail("expected a key");
            }
            int keyStart = pos;
            String key = string();
            int keyEnd = pos;
            skip();
            if (!take(':')) {
                throw fail("expected ':'");
            }
            skip();
            members.add(new Member(key, keyStart, keyEnd, value(depth + 1)));
            duplicates |= !keys.add(key);
            skip();
            if (take('}')) {
                return new Span(Kind.OBJECT, start, pos, null, members, List.of(), duplicates);
            }
            if (!take(',')) {
                throw fail("expected ',' or '}'");
            }
        }
    }

    private Span array(int depth) throws JsonEditException {
        int start = pos++;
        List<Span> items = new ArrayList<>();
        skip();
        if (take(']')) {
            return new Span(Kind.ARRAY, start, pos, null, List.of(), items, false);
        }
        while (true) {
            skip();
            items.add(value(depth + 1));
            skip();
            if (take(']')) {
                return new Span(Kind.ARRAY, start, pos, null, List.of(), items, false);
            }
            if (!take(',')) {
                throw fail("expected ',' or ']'");
            }
        }
    }

    private Span literal() throws JsonEditException {
        int start = pos;
        while (pos < text.length() && isLiteral(text.charAt(pos))) {
            pos++;
        }
        String word = text.substring(start, pos);
        if (!word.equals("true") && !word.equals("false") && !word.equals("null") && !isNumber(word)) {
            pos = start;
            throw fail("unexpected '" + (word.isEmpty() ? String.valueOf(text.charAt(start)) : word) + "'");
        }
        return new Span(Kind.LITERAL, start, pos, null, List.of(), List.of(), false);
    }

    private static boolean isLiteral(char c) {
        return c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '-' || c == '+' || c == '.';
    }

    private static boolean isNumber(String word) {
        int i = word.startsWith("-") ? 1 : 0;
        int digits = digits(word, i);
        if (digits == 0 || digits > 1 && word.charAt(i) == '0') {
            return false;
        }
        i += digits;
        if (i < word.length() && word.charAt(i) == '.') {
            int fraction = digits(word, i + 1);
            if (fraction == 0) {
                return false;
            }
            i += 1 + fraction;
        }
        if (i < word.length() && (word.charAt(i) == 'e' || word.charAt(i) == 'E')) {
            i++;
            if (i < word.length() && (word.charAt(i) == '+' || word.charAt(i) == '-')) {
                i++;
            }
            int exponent = digits(word, i);
            if (exponent == 0) {
                return false;
            }
            i += exponent;
        }
        return i == word.length();
    }

    private static int digits(String word, int from) {
        int i = from;
        while (i < word.length() && word.charAt(i) >= '0' && word.charAt(i) <= '9') {
            i++;
        }
        return i - from;
    }

    private String string() throws JsonEditException {
        StringBuilder out = new StringBuilder();
        pos++;
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') {
                return out.toString();
            }
            if (c < 0x20) {
                pos--;
                throw fail("a control character in a string");
            }
            if (c != '\\') {
                out.append(c);
                continue;
            }
            if (pos >= text.length()) {
                break;
            }
            char escaped = text.charAt(pos++);
            switch (escaped) {
                case '"', '\\', '/' -> out.append(escaped);
                case 'b' -> out.append('\b');
                case 'f' -> out.append('\f');
                case 'n' -> out.append('\n');
                case 'r' -> out.append('\r');
                case 't' -> out.append('\t');
                case 'u' -> out.append(unicode());
                default -> throw fail("unknown escape \\" + escaped);
            }
        }
        throw fail("a string that does not end");
    }

    private char unicode() throws JsonEditException {
        if (pos + 4 > text.length()) {
            throw fail("a broken \\u escape");
        }
        int value = 0;
        for (int i = 0; i < 4; i++) {
            char c = text.charAt(pos + i);
            int digit = c <= 'f' ? Character.digit(c, 16) : -1;
            if (digit < 0) {
                throw fail("a broken \\u escape");
            }
            value = value * 16 + digit;
        }
        pos += 4;
        return (char) value;
    }

    private boolean take(char c) {
        if (pos < text.length() && text.charAt(pos) == c) {
            pos++;
            return true;
        }
        return false;
    }

    private void skip() {
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (c != ' ' && c != '\t' && c != '\n' && c != '\r') {
                return;
            }
            pos++;
        }
    }

    private JsonEditException fail(String message) {
        int line = 1;
        int column = 1;
        for (int i = 0; i < Math.min(pos, text.length()); i++) {
            if (text.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new JsonEditException("Invalid JSON at line " + line + ", column " + column + ": " + message);
    }
}
