package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import java.util.OptionalInt;

public final class Keys {
    private static final int MAX_INDEX_DIGITS = 6;

    private Keys() {}

    public static boolean isValid(String key) {
        if (key == null || key.isEmpty()) {
            return false;
        }
        for (int i = 0; i < key.length(); i++) {
            char c = key.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '_' || c == '-' || c == '.' || c == '/')) {
                return false;
            }
        }
        return true;
    }

    public static boolean isIndexKey(String key) {
        if (key == null || key.isEmpty()) {
            return false;
        }
        for (int i = 0; i < key.length(); i++) {
            if (key.charAt(i) < '0' || key.charAt(i) > '9') {
                return false;
            }
        }
        return true;
    }

    public static OptionalInt position(String key, int size) {
        if (!isIndexKey(key) || key.length() > MAX_INDEX_DIGITS) {
            return OptionalInt.empty();
        }
        int position = Integer.parseInt(key);
        return position < size ? OptionalInt.of(position) : OptionalInt.empty();
    }

    public static String requireValid(String key, String what, ParseContext ctx) throws ContentException {
        if (!isValid(key)) {
            throw ctx.fail("Invalid " + what + " '" + key + "' (use letters, digits, _ - . /)");
        }
        return key;
    }

    public static String keyOrIndex(ContentFields fields, String field, int index) throws ContentException {
        return keyOr(fields, field, Integer.toString(index));
    }

    public static String keyOr(ContentFields fields, String field, String unnamedKey) throws ContentException {
        String explicit = fields.optString(field);
        return explicit == null ? unnamedKey : requireValid(explicit, "id", fields.at(field));
    }
}
