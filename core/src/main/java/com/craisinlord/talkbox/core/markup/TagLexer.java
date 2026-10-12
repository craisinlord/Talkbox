package com.craisinlord.talkbox.core.markup;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class TagLexer {
    static final int NOT_A_TAG = -1;

    private final String body;
    private final int start;
    private final int end;
    private int position;

    private TagLexer(String body, int start, int end) {
        this.body = body;
        this.start = start;
        this.end = end;
    }

    static int findTagEnd(String source, int openBracket) {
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

    static RawTag lex(String source, int openBracket, int closeBracket) {
        String trimmed = source.substring(openBracket + 1, closeBracket).strip();
        return new TagLexer(trimmed, openBracket, closeBracket + 1).lexBody();
    }

    static boolean isValidName(String name) {
        if (name == null || name.isEmpty() || !isNameStart(name.charAt(0))) {
            return false;
        }
        int colon = name.indexOf(':');
        for (int i = 1; i < name.length(); i++) {
            boolean separator = i == colon && i + 1 < name.length() && isNameStart(name.charAt(i + 1));
            if (!separator && !isNamePart(name.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private RawTag lexBody() {
        if (body.isEmpty()) {
            return broken("Empty tag []");
        }
        if (body.equals("/")) {
            return new RawTag(RawTag.Form.CLOSE_ALL, null, null, Map.of(), null, start, end);
        }
        if (body.charAt(0) == '/') {
            String name = body.substring(1).strip();
            if (!isValidName(name)) {
                return broken("Invalid closing tag [/" + name + "]; closing tags take only a name");
            }
            return new RawTag(RawTag.Form.CLOSE, normalize(name), null, Map.of(), null, start, end);
        }
        boolean selfClosing = body.charAt(body.length() - 1) == '/';
        int contentEnd = selfClosing ? body.length() - 1 : body.length();
        return lexOpener(contentEnd, selfClosing ? RawTag.Form.SELF_CLOSING : RawTag.Form.OPEN);
    }

    private RawTag lexOpener(int contentEnd, RawTag.Form form) {
        String name = readName(contentEnd);
        if (name.isEmpty()) {
            return broken("Tag must start with a name, found '" + body + "'");
        }
        String value = null;
        if (position < contentEnd && body.charAt(position) == '=') {
            position++;
            value = readValue(contentEnd);
            if (value == null) {
                return broken(valueProblem(contentEnd, name));
            }
        }
        Map<String, String> attributes = new LinkedHashMap<>();
        while (true) {
            int beforeSpace = position;
            skipWhitespace(contentEnd);
            if (position >= contentEnd) {
                break;
            }
            if (position == beforeSpace) {
                return broken("Expected a space before '" + body.substring(position, contentEnd) + "' in tag [" + name + "]");
            }
            String key = readName(contentEnd);
            if (key.isEmpty()) {
                return broken("Unexpected character '" + body.charAt(position) + "' in tag [" + name + "]");
            }
            String attributeValue = "true";
            if (position < contentEnd && body.charAt(position) == '=') {
                position++;
                attributeValue = readValue(contentEnd);
                if (attributeValue == null) {
                    return broken(valueProblem(contentEnd, key));
                }
            }
            String normalizedKey = normalize(key);
            if (attributes.putIfAbsent(normalizedKey, attributeValue) != null) {
                return broken("Duplicate attribute '" + normalizedKey + "' in tag [" + name + "]");
            }
        }
        Map<String, String> frozen = attributes.isEmpty() ? Map.of() : Collections.unmodifiableMap(attributes);
        return new RawTag(form, normalize(name), value, frozen, null, start, end);
    }

    private String valueProblem(int contentEnd, String key) {
        if (position < contentEnd && body.charAt(position) == '"') {
            return "Unterminated quoted value for '" + key + "'";
        }
        return "Missing value after '" + key + "='";
    }

    private String readName(int contentEnd) {
        int nameStart = position;
        if (position < contentEnd && isNameStart(body.charAt(position))) {
            position++;
            readNameParts(contentEnd);
            if (position + 1 < contentEnd && body.charAt(position) == ':' && isNameStart(body.charAt(position + 1))) {
                position += 2;
                readNameParts(contentEnd);
            }
        }
        return body.substring(nameStart, position);
    }

    private void readNameParts(int contentEnd) {
        while (position < contentEnd && isNamePart(body.charAt(position))) {
            position++;
        }
    }

    private String readValue(int contentEnd) {
        if (position >= contentEnd || Character.isWhitespace(body.charAt(position))) {
            return null;
        }
        if (body.charAt(position) == '"') {
            return readQuoted(contentEnd);
        }
        int valueStart = position;
        while (position < contentEnd && !Character.isWhitespace(body.charAt(position))) {
            position++;
        }
        return body.substring(valueStart, position);
    }

    private String readQuoted(int contentEnd) {
        int saved = position;
        position++;
        StringBuilder value = new StringBuilder();
        while (position < contentEnd) {
            char c = body.charAt(position);
            if (c == '\\' && position + 1 < contentEnd) {
                value.append(body.charAt(position + 1));
                position += 2;
            } else if (c == '"') {
                position++;
                return value.toString();
            } else {
                value.append(c);
                position++;
            }
        }
        position = saved;
        return null;
    }

    private void skipWhitespace(int contentEnd) {
        while (position < contentEnd && Character.isWhitespace(body.charAt(position))) {
            position++;
        }
    }

    private RawTag broken(String problem) {
        return RawTag.broken(problem, start, end);
    }

    private static String normalize(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static boolean isNameStart(char c) {
        return (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c == '_';
    }

    private static boolean isNamePart(char c) {
        return isNameStart(c) || (c >= '0' && c <= '9') || c == '-';
    }
}
