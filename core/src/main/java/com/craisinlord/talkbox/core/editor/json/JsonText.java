package com.craisinlord.talkbox.core.editor.json;

import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class JsonText {
    private JsonText() {}

    static String write(JsonElement json, JsonStyle style, String lineIndent, int column) {
        String inline = inline(json, style.minified());
        if (style.minified() || column + inline.length() <= JsonStyle.MAX_COLUMNS || !json.isJsonObject() && !json.isJsonArray()) {
            return inline;
        }
        String inner = lineIndent + style.indent();
        List<String> parts = new ArrayList<>();
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(item -> parts.add(inner + write(item, style, inner, inner.length())));
        } else {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
                String key = string(entry.getKey()) + ": ";
                parts.add(inner + key + write(entry.getValue(), style, inner, inner.length() + key.length()));
            }
        }
        char open = json.isJsonArray() ? '[' : '{';
        char close = json.isJsonArray() ? ']' : '}';
        return open + style.newline() + String.join("," + style.newline(), parts) + style.newline() + lineIndent + close;
    }

    static String inline(JsonElement json, boolean minified) {
        if (json.isJsonNull()) {
            return "null";
        }
        if (json.isJsonPrimitive()) {
            return json.getAsJsonPrimitive().isString() ? string(json.getAsString()) : json.getAsString();
        }
        List<String> parts = new ArrayList<>();
        String comma = minified ? "," : ", ";
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(item -> parts.add(inline(item, minified)));
            return "[" + String.join(comma, parts) + "]";
        }
        for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject().entrySet()) {
            parts.add(string(entry.getKey()) + (minified ? ":" : ": ") + inline(entry.getValue(), minified));
        }
        if (parts.isEmpty()) {
            return "{}";
        }
        String pad = minified ? "" : " ";
        return "{" + pad + String.join(comma, parts) + pad + "}";
    }

    static String string(String text) {
        StringBuilder out = new StringBuilder(text.length() + 2).append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                case '\b' -> out.append("\\b");
                case '\f' -> out.append("\\f");
                default -> {
                    if (c < 0x20 || c == 0x7F || lone(text, i)) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        return out.append('"').toString();
    }

    private static boolean lone(String text, int index) {
        char c = text.charAt(index);
        if (Character.isHighSurrogate(c)) {
            return index + 1 >= text.length() || !Character.isLowSurrogate(text.charAt(index + 1));
        }
        return Character.isLowSurrogate(c) && (index == 0 || !Character.isHighSurrogate(text.charAt(index - 1)));
    }
}
