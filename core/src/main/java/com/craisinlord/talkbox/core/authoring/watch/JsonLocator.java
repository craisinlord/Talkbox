package com.craisinlord.talkbox.core.authoring.watch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsonLocator {
    private static final int MAX_DEPTH = 256;

    private static final class Value {
        final int line;
        final Map<String, Value> fields = new LinkedHashMap<>();
        final List<Value> items = new ArrayList<>();

        Value(int line) {
            this.line = line;
        }
    }

    private final String text;
    private int pos;
    private int line = 1;

    private JsonLocator(String text) {
        this.text = text;
    }

    public static int line(String json, String location) {
        if (json == null || json.isEmpty()) {
            return 1;
        }
        Value root;
        try {
            root = new JsonLocator(json).parse();
        } catch (RuntimeException e) {
            return 1;
        }
        if (root == null) {
            return 1;
        }
        if (location == null || location.isBlank()) {
            return root.line;
        }
        return resolve(root, location.strip(), root.line);
    }

    private static int resolve(Value value, String rest, int best) {
        if (rest.isEmpty()) {
            return value.line;
        }
        if (rest.startsWith(".")) {
            return resolve(value, rest.substring(1), best);
        }
        if (rest.startsWith("[")) {
            int close = rest.indexOf(']');
            if (close > 0) {
                try {
                    int index = Integer.parseInt(rest.substring(1, close).strip());
                    if (index >= 0 && index < value.items.size()) {
                        return resolve(value.items.get(index), rest.substring(close + 1), value.items.get(index).line);
                    }
                } catch (NumberFormatException e) {
                    return value.line;
                }
            }
            return value.line;
        }
        String matched = null;
        for (String key : value.fields.keySet()) {
            if (rest.startsWith(key) && (rest.length() == key.length() || rest.charAt(key.length()) == '.' || rest.charAt(key.length()) == '[')
                    && (matched == null || key.length() > matched.length())) {
                matched = key;
            }
        }
        if (matched == null) {
            return value.line;
        }
        Value child = value.fields.get(matched);
        return resolve(child, rest.substring(matched.length()), child.line);
    }

    private Value parse() {
        skip();
        if (pos >= text.length()) {
            return null;
        }
        return value(0);
    }

    private Value value(int depth) {
        if (depth > MAX_DEPTH) {
            throw new IllegalStateException("too deep");
        }
        skip();
        Value value = new Value(line);
        if (pos >= text.length()) {
            return value;
        }
        char c = text.charAt(pos);
        if (c == '{') {
            pos++;
            while (true) {
                skip();
                if (pos >= text.length()) {
                    return value;
                }
                if (text.charAt(pos) == '}') {
                    pos++;
                    return value;
                }
                if (text.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                int keyLine = line;
                String key = text.charAt(pos) == '"' ? string() : bare();
                skip();
                if (pos < text.length() && text.charAt(pos) == ':') {
                    pos++;
                }
                skip();
                Value child = value(depth + 1);
                Value placed = child.line == keyLine ? child : new Value(keyLine);
                if (placed != child) {
                    placed.fields.putAll(child.fields);
                    placed.items.addAll(child.items);
                }
                value.fields.putIfAbsent(key, placed);
            }
        }
        if (c == '[') {
            pos++;
            while (true) {
                skip();
                if (pos >= text.length()) {
                    return value;
                }
                if (text.charAt(pos) == ']') {
                    pos++;
                    return value;
                }
                if (text.charAt(pos) == ',') {
                    pos++;
                    continue;
                }
                value.items.add(value(depth + 1));
            }
        }
        if (c == '"') {
            string();
            return value;
        }
        bare();
        return value;
    }

    private String string() {
        StringBuilder out = new StringBuilder();
        pos++;
        while (pos < text.length()) {
            char c = text.charAt(pos++);
            if (c == '"') {
                return out.toString();
            }
            if (c == '\n') {
                line++;
            }
            if (c == '\\' && pos < text.length()) {
                char escaped = text.charAt(pos++);
                switch (escaped) {
                    case 'n' -> out.append('\n');
                    case 't' -> out.append('\t');
                    case 'r' -> out.append('\r');
                    case 'b' -> out.append('\b');
                    case 'f' -> out.append('\f');
                    case 'u' -> {
                        if (pos + 4 <= text.length()) {
                            try {
                                out.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                            } catch (NumberFormatException e) {
                                out.append('?');
                            }
                            pos += 4;
                        }
                    }
                    default -> out.append(escaped);
                }
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    private String bare() {
        int start = pos;
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (c == ',' || c == '}' || c == ']' || c == ':' || Character.isWhitespace(c)) {
                break;
            }
            pos++;
        }
        if (pos == start && pos < text.length()) {
            pos++;
        }
        return text.substring(start, pos);
    }

    private void skip() {
        while (pos < text.length()) {
            char c = text.charAt(pos);
            if (c == '\n') {
                line++;
                pos++;
            } else if (Character.isWhitespace(c) || c == '﻿') {
                pos++;
            } else {
                break;
            }
        }
    }
}
