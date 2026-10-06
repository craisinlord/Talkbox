package com.craisinlord.talkbox.core.client.input;

public enum ControlContext {
    DIALOGUE_LINES,
    DIALOGUE_CHOICES,
    DIALOGUE_INPUT,
    DIALOGUE_HAND_IN,
    DIALOGUE_BACKLOG,
    DIALOGUE_HIDDEN,
    JOURNAL,
    SETTINGS,
    CINEMATIC;

    public boolean dialogue() {
        return this == DIALOGUE_LINES || this == DIALOGUE_CHOICES || this == DIALOGUE_INPUT
                || this == DIALOGUE_HAND_IN || this == DIALOGUE_BACKLOG || this == DIALOGUE_HIDDEN;
    }

    public boolean usesDefaultNavigation() {
        return this == DIALOGUE_INPUT;
    }
}
