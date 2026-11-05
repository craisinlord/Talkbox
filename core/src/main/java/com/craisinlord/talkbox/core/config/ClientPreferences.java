package com.craisinlord.talkbox.core.config;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.Objects;

public record ClientPreferences(
        TextSpeed textSpeed,
        boolean autoAdvance,
        int autoAdvanceDelayMillis,
        double textScale,
        double boxOpacity,
        boolean reduceMotion,
        boolean disableCameraMotion,
        boolean disableFovChange,
        boolean cleanFont,
        double voiceVolume,
        double musicVolume,
        int backlogSize,
        boolean showBarks,
        TbId themeOverride,
        boolean showToasts,
        boolean highContrast) {

    public static final int MIN_AUTO_ADVANCE_DELAY = 0;
    public static final int MAX_AUTO_ADVANCE_DELAY = 30_000;
    public static final double MIN_TEXT_SCALE = 0.5;
    public static final double MAX_TEXT_SCALE = 3.0;
    public static final int MAX_BACKLOG_SIZE = 1000;

    public static final ClientPreferences DEFAULTS = new ClientPreferences(
            TextSpeed.NORMAL, false, 1500, 1.0, 0.85, false, false, false, false, 1.0, 1.0, 100, true, null, true, false);

    public ClientPreferences {
        Objects.requireNonNull(textSpeed, "textSpeed");
        autoAdvanceDelayMillis = Math.max(MIN_AUTO_ADVANCE_DELAY, Math.min(MAX_AUTO_ADVANCE_DELAY, autoAdvanceDelayMillis));
        textScale = clamp(textScale, MIN_TEXT_SCALE, MAX_TEXT_SCALE, 1.0);
        boxOpacity = clamp(boxOpacity, 0.0, 1.0, 0.85);
        voiceVolume = clamp(voiceVolume, 0.0, 1.0, 1.0);
        musicVolume = clamp(musicVolume, 0.0, 1.0, 1.0);
        backlogSize = Math.max(0, Math.min(MAX_BACKLOG_SIZE, backlogSize));
    }

    public boolean hasThemeOverride() {
        return themeOverride != null;
    }

    public TbId effectiveTheme() {
        return highContrast ? ThemeDefinition.HIGH_CONTRAST_ID : themeOverride;
    }

    public double effectiveBoxOpacity() {
        return highContrast ? 1.0 : boxOpacity;
    }

    public Builder toBuilder() {
        return new Builder(this);
    }

    public static Builder builder() {
        return new Builder(DEFAULTS);
    }

    private static double clamp(double value, double min, double max, double fallback) {
        if (Double.isNaN(value)) {
            return fallback;
        }
        return Math.max(min, Math.min(max, value));
    }

    public static final class Builder {
        private TextSpeed textSpeed;
        private boolean autoAdvance;
        private int autoAdvanceDelayMillis;
        private double textScale;
        private double boxOpacity;
        private boolean reduceMotion;
        private boolean disableCameraMotion;
        private boolean disableFovChange;
        private boolean cleanFont;
        private double voiceVolume;
        private double musicVolume;
        private int backlogSize;
        private boolean showBarks;
        private TbId themeOverride;
        private boolean showToasts;
        private boolean highContrast;

        private Builder(ClientPreferences from) {
            textSpeed = from.textSpeed;
            autoAdvance = from.autoAdvance;
            autoAdvanceDelayMillis = from.autoAdvanceDelayMillis;
            textScale = from.textScale;
            boxOpacity = from.boxOpacity;
            reduceMotion = from.reduceMotion;
            disableCameraMotion = from.disableCameraMotion;
            disableFovChange = from.disableFovChange;
            cleanFont = from.cleanFont;
            voiceVolume = from.voiceVolume;
            musicVolume = from.musicVolume;
            backlogSize = from.backlogSize;
            showBarks = from.showBarks;
            themeOverride = from.themeOverride;
            showToasts = from.showToasts;
            highContrast = from.highContrast;
        }

        public Builder textSpeed(TextSpeed value) {
            textSpeed = Objects.requireNonNull(value, "textSpeed");
            return this;
        }

        public Builder autoAdvance(boolean value) {
            autoAdvance = value;
            return this;
        }

        public Builder autoAdvanceDelayMillis(int value) {
            autoAdvanceDelayMillis = value;
            return this;
        }

        public Builder textScale(double value) {
            textScale = value;
            return this;
        }

        public Builder boxOpacity(double value) {
            boxOpacity = value;
            return this;
        }

        public Builder reduceMotion(boolean value) {
            reduceMotion = value;
            return this;
        }

        public Builder disableCameraMotion(boolean value) {
            disableCameraMotion = value;
            return this;
        }

        public Builder disableFovChange(boolean value) {
            disableFovChange = value;
            return this;
        }

        public Builder cleanFont(boolean value) {
            cleanFont = value;
            return this;
        }

        public Builder voiceVolume(double value) {
            voiceVolume = value;
            return this;
        }

        public Builder musicVolume(double value) {
            musicVolume = value;
            return this;
        }

        public Builder backlogSize(int value) {
            backlogSize = value;
            return this;
        }

        public Builder showBarks(boolean value) {
            showBarks = value;
            return this;
        }

        public Builder themeOverride(TbId value) {
            themeOverride = value;
            return this;
        }

        public Builder showToasts(boolean value) {
            showToasts = value;
            return this;
        }

        public Builder highContrast(boolean value) {
            highContrast = value;
            return this;
        }

        public ClientPreferences build() {
            return new ClientPreferences(textSpeed, autoAdvance, autoAdvanceDelayMillis, textScale, boxOpacity, reduceMotion,
                    disableCameraMotion, disableFovChange, cleanFont, voiceVolume, musicVolume, backlogSize, showBarks,
                    themeOverride, showToasts, highContrast);
        }
    }
}
