package com.craisinlord.talkbox.core.client.settings;

import java.util.Locale;

public enum SettingCategory {
    TEXT("Text"),
    DISPLAY("Display"),
    MOTION("Motion and camera"),
    AUDIO("Audio");

    private final String fallback;

    SettingCategory(String fallback) {
        this.fallback = fallback;
    }

    public Label label() {
        return Label.of("talkbox.settings.category." + name().toLowerCase(Locale.ROOT), fallback);
    }
}
