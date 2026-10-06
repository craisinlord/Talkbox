package com.craisinlord.talkbox.core.style;

import java.util.OptionalInt;

public final class ColorCodec {
    public static final int OPAQUE_ALPHA = 0xFF000000;

    private ColorCodec() {}

    public static boolean looksLikeHex(String value) {
        return value != null && value.startsWith("#");
    }

    public static OptionalInt parseHex(String value) {
        if (!looksLikeHex(value)) {
            return OptionalInt.empty();
        }
        String digits = value.substring(1);
        if (!isHexDigits(digits)) {
            return OptionalInt.empty();
        }
        switch (digits.length()) {
            case 3:
                return OptionalInt.of(OPAQUE_ALPHA | expandShortHex(digits));
            case 6:
                return OptionalInt.of(OPAQUE_ALPHA | Integer.parseInt(digits, 16));
            case 8:
                return OptionalInt.of(Integer.parseUnsignedInt(digits, 16));
            default:
                return OptionalInt.empty();
        }
    }

    private static int expandShortHex(String digits) {
        int result = 0;
        for (int i = 0; i < 3; i++) {
            int nibble = Character.digit(digits.charAt(i), 16);
            result = (result << 8) | (nibble << 4) | nibble;
        }
        return result;
    }

    private static boolean isHexDigits(String digits) {
        if (digits.isEmpty()) {
            return false;
        }
        for (int i = 0; i < digits.length(); i++) {
            if (Character.digit(digits.charAt(i), 16) < 0) {
                return false;
            }
        }
        return true;
    }
}
