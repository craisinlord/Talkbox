package com.craisinlord.talkbox.core.client.input;

import com.craisinlord.talkbox.core.client.settings.Label;
import java.util.Locale;

public enum ControllerAction {
    ADVANCE("Talkbox: continue or confirm"),
    BACK("Talkbox: back or leave"),
    UP("Talkbox: move up"),
    DOWN("Talkbox: move down"),
    LEFT("Talkbox: decrease"),
    RIGHT("Talkbox: increase"),
    BACKLOG("Talkbox: conversation history"),
    SECONDARY("Talkbox: fast-forward, skip or reset"),
    TAB_PREVIOUS("Talkbox: previous tab"),
    TAB_NEXT("Talkbox: next tab"),
    JOURNAL("Talkbox: open journal");

    private final String fallbackName;

    ControllerAction(String fallbackName) {
        this.fallbackName = fallbackName;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public Label bindingName() {
        return Label.of("talkbox.controller." + id(), fallbackName);
    }

    public boolean screenOnly() {
        return this != JOURNAL;
    }
}
