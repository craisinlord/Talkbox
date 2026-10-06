package com.craisinlord.talkbox.core.typewriter;

public enum PunctuationClass {
    NONE,
    MEDIUM,
    LONG,
    LONGER;

    static PunctuationClass of(char c) {
        switch (c) {
            case ',':
            case ';':
            case ':':
            case '、':
            case '，':
            case '；':
            case '：':
                return MEDIUM;
            case '.':
            case '!':
            case '?':
            case '。':
            case '！':
            case '？':
            case '．':
                return LONG;
            case '…':
            case '‥':
                return LONGER;
            default:
                return NONE;
        }
    }

    static boolean isFullWidth(char c) {
        return c >= '　' && c <= '〿' || c >= '＀' && c <= '￯';
    }

    PunctuationClass max(PunctuationClass other) {
        return other.ordinal() > ordinal() ? other : this;
    }
}
