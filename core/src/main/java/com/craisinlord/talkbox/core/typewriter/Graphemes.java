package com.craisinlord.talkbox.core.typewriter;

final class Graphemes {
    private static final char ZERO_WIDTH_JOINER = '‍';

    private Graphemes() {
    }

    static boolean continuesCluster(String text, int index) {
        if (index <= 0) {
            return false;
        }
        char c = text.charAt(index);
        char previous = text.charAt(index - 1);
        if (Character.isLowSurrogate(c) && Character.isHighSurrogate(previous)) {
            return true;
        }
        if (c == ZERO_WIDTH_JOINER || previous == ZERO_WIDTH_JOINER) {
            return true;
        }
        int codePoint = text.codePointAt(index);
        if (isVariationSelector(codePoint)) {
            return true;
        }
        int type = Character.getType(codePoint);
        return type == Character.NON_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.COMBINING_SPACING_MARK;
    }

    private static boolean isVariationSelector(int codePoint) {
        return (codePoint >= 0xFE00 && codePoint <= 0xFE0F) || (codePoint >= 0xE0100 && codePoint <= 0xE01EF);
    }
}
