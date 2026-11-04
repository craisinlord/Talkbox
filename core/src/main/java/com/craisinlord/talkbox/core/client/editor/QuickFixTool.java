package com.craisinlord.talkbox.core.client.editor;

import java.util.Locale;

public enum QuickFixTool {
    BOLD("B", "[b][/b]"),
    ITALIC("I", "[i][/i]"),
    COLOR("Color", "[color=gold][/color]"),
    SHAKE("Shake", "[shake][/shake]"),
    WAVE("Wave", "[wave][/wave]"),
    PAUSE("Pause", "[pause=0.5/]"),
    PLAYER("Player", "[player/]");

    private final String label;
    private final String markup;

    QuickFixTool(String label, String markup) {
        this.label = label;
        this.markup = markup;
    }

    public String key() {
        return "talkbox.editor.tool." + name().toLowerCase(Locale.ROOT);
    }

    public String label() {
        return label;
    }

    public String markup() {
        return markup;
    }

    public String around(String selected) {
        int split = markup.length() - caretBack();
        return caretBack() == 0 ? selected + markup : markup.substring(0, split) + selected + markup.substring(split);
    }

    public int caretBack() {
        int close = markup.indexOf("[/");
        return close < 0 ? 0 : markup.length() - close;
    }
}
