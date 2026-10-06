package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.TextSpeed;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SettingsCatalog {
    public static final String TEXT_SPEED = "text_speed";
    public static final String AUTO_ADVANCE = "auto_advance";
    public static final String AUTO_ADVANCE_DELAY = "auto_advance_delay";
    public static final String TEXT_SCALE = "text_scale";
    public static final String CLEAN_FONT = "clean_font";
    public static final String HIGH_CONTRAST = "high_contrast";
    public static final String THEME = "theme";
    public static final String BOX_OPACITY = "box_opacity";
    public static final String BACKLOG_SIZE = "backlog_size";
    public static final String SHOW_BARKS = "show_barks";
    public static final String SHOW_TOASTS = "show_toasts";
    public static final String REDUCE_MOTION = "reduce_motion";
    public static final String DISABLE_CAMERA_MOTION = "disable_camera_motion";
    public static final String DISABLE_FOV_CHANGE = "disable_fov_change";
    public static final String VOICE_VOLUME = "voice_volume";
    public static final String MUSIC_VOLUME = "music_volume";

    public static final double TEXT_SCALE_STEP = 0.25;
    public static final double PERCENT_STEP = 0.05;
    public static final int DELAY_STEP_MS = 250;
    public static final int BACKLOG_STEP = 10;
    public static final Label AUTHORED_THEME = Label.of("talkbox.settings.theme.authored", "As written");
    public static final Label INSTANT_LIMITED = Label.of("talkbox.settings.text_speed.limited",
            "This server plays Instant as Fast");
    public static final Label BACKLOG_OFF = Label.of("talkbox.settings.backlog_size.off", "Off");

    private SettingsCatalog() {}

    public static List<SettingOption> standard(List<TbId> themes) {
        List<SettingOption> options = new ArrayList<>();
        options.add(new ChoiceSetting<>(TEXT_SPEED, SettingCategory.TEXT, "Text speed",
                "How fast lines type out. Instant shows the whole line at once.",
                Arrays.asList(TextSpeed.values()), ClientPreferences::textSpeed, ClientPreferences.Builder::textSpeed,
                SettingsCatalog::speedLabel,
                (speed, server) -> speed.isInstant() && !server.allowInstantText() ? Optional.of(INSTANT_LIMITED) : Optional.empty()));
        options.add(new ToggleSetting(AUTO_ADVANCE, SettingCategory.TEXT, "Auto-advance",
                "Move to the next line on its own once a line has finished.",
                ClientPreferences::autoAdvance, ClientPreferences.Builder::autoAdvance));
        options.add(new SliderSetting(AUTO_ADVANCE_DELAY, SettingCategory.TEXT, "Auto-advance delay",
                "How long a finished line stays before auto-advance moves on. Longer lines wait a little more.",
                ClientPreferences::autoAdvance, ClientPreferences.MIN_AUTO_ADVANCE_DELAY, ClientPreferences.MAX_AUTO_ADVANCE_DELAY,
                DELAY_STEP_MS, ClientPreferences::autoAdvanceDelayMillis,
                (builder, value) -> builder.autoAdvanceDelayMillis((int) Math.round(value)), SettingsCatalog::seconds));
        options.add(new SliderSetting(TEXT_SCALE, SettingCategory.TEXT, "Text size",
                "Size of dialogue text.", prefs -> true, ClientPreferences.MIN_TEXT_SCALE, ClientPreferences.MAX_TEXT_SCALE,
                TEXT_SCALE_STEP, ClientPreferences::textScale, ClientPreferences.Builder::textScale, SettingsCatalog::scale));
        options.add(new ToggleSetting(CLEAN_FONT, SettingCategory.TEXT, "Clean font",
                "Always use the standard Minecraft font, even when a speaker has a custom one.",
                ClientPreferences::cleanFont, ClientPreferences.Builder::cleanFont));
        options.add(new ToggleSetting(HIGH_CONTRAST, SettingCategory.DISPLAY, "High contrast",
                "Solid black boxes and bright text everywhere. Replaces the theme and box opacity.",
                ClientPreferences::highContrast, ClientPreferences.Builder::highContrast));
        List<TbId> themeValues = new ArrayList<>();
        themeValues.add(null);
        themeValues.addAll(themes);
        options.add(new ChoiceSetting<>(THEME, SettingCategory.DISPLAY, "Theme",
                "Use one theme for every dialogue box, journal and tracker instead of the ones the pack chose.",
                prefs -> !prefs.highContrast(), themeValues, ClientPreferences::themeOverride, ClientPreferences.Builder::themeOverride,
                SettingsCatalog::themeLabel));
        options.add(new SliderSetting(BOX_OPACITY, SettingCategory.DISPLAY, "Box opacity",
                "How solid the dialogue box background is.", prefs -> !prefs.highContrast(), 0, 1, PERCENT_STEP,
                ClientPreferences::boxOpacity, ClientPreferences.Builder::boxOpacity, SettingsCatalog::percent));
        options.add(new SliderSetting(BACKLOG_SIZE, SettingCategory.DISPLAY, "History length",
                "How many lines the conversation history keeps.", prefs -> true, 0, ClientPreferences.MAX_BACKLOG_SIZE,
                BACKLOG_STEP, ClientPreferences::backlogSize,
                (builder, value) -> builder.backlogSize((int) Math.round(value)), SettingsCatalog::backlogLabel));
        options.add(new ToggleSetting(SHOW_BARKS, SettingCategory.DISPLAY, "Speech bubbles",
                "Show the short lines NPCs say over their heads.",
                ClientPreferences::showBarks, ClientPreferences.Builder::showBarks));
        options.add(new ToggleSetting(SHOW_TOASTS, SettingCategory.DISPLAY, "Quest and relationship toasts",
                "Pop-ups when a quest starts or ends, or a relationship tier changes. Version warnings always show.",
                ClientPreferences::showToasts, ClientPreferences.Builder::showToasts));
        options.add(new ToggleSetting(REDUCE_MOTION, SettingCategory.MOTION, "Disable shake and wave",
                "Text effects stay still, and animated colors stop moving.",
                ClientPreferences::reduceMotion, ClientPreferences.Builder::reduceMotion));
        options.add(new ToggleSetting(DISABLE_CAMERA_MOTION, SettingCategory.MOTION, "Disable camera motion",
                "The camera does not turn toward the NPC you are talking to.",
                ClientPreferences::disableCameraMotion, ClientPreferences.Builder::disableCameraMotion));
        options.add(new ToggleSetting(DISABLE_FOV_CHANGE, SettingCategory.MOTION, "Disable FOV change",
                "The field of view does not zoom in during conversations.",
                ClientPreferences::disableFovChange, ClientPreferences.Builder::disableFovChange));
        options.add(new SliderSetting(VOICE_VOLUME, SettingCategory.AUDIO, "Voice volume",
                "Volume of typing sounds and voice clips.", prefs -> true, 0, 1, PERCENT_STEP,
                ClientPreferences::voiceVolume, ClientPreferences.Builder::voiceVolume, SettingsCatalog::percent));
        options.add(new SliderSetting(MUSIC_VOLUME, SettingCategory.AUDIO, "Dialogue music volume",
                "Volume of music started by dialogues and cutscenes.", prefs -> true, 0, 1, PERCENT_STEP,
                ClientPreferences::musicVolume, ClientPreferences.Builder::musicVolume, SettingsCatalog::percent));
        return List.copyOf(options);
    }

    public static Label speedLabel(TextSpeed speed) {
        String name = speed.serializedName();
        String fallback = name.substring(0, 1).toUpperCase(Locale.ROOT) + name.substring(1);
        return Label.of("talkbox.settings.text_speed." + name, fallback);
    }

    public static Label themeLabel(TbId theme) {
        return theme == null ? AUTHORED_THEME : Label.literal(themeName(theme));
    }

    public static String themeName(TbId theme) {
        String path = theme.path();
        int slash = path.lastIndexOf('/');
        String leaf = slash >= 0 ? path.substring(slash + 1) : path;
        StringBuilder out = new StringBuilder(leaf.length());
        boolean upper = true;
        for (char c : leaf.toCharArray()) {
            if (c == '_' || c == '-') {
                out.append(' ');
                upper = true;
            } else if (upper) {
                out.append(Character.toUpperCase(c));
                upper = false;
            } else {
                out.append(c);
            }
        }
        String name = out.toString();
        return TbId.DEFAULT_NAMESPACE.equals(theme.namespace()) ? name : name + " (" + theme.namespace() + ")";
    }

    public static Label percent(double value) {
        return Label.literal(Math.round(value * 100) + "%");
    }

    public static Label seconds(double millis) {
        return Label.literal(trim(millis / 1000.0, 2) + " s");
    }

    public static Label scale(double value) {
        return Label.literal(trim(value, 2) + "x");
    }

    public static Label backlogLabel(double value) {
        long lines = Math.round(value);
        return lines <= 0 ? BACKLOG_OFF : Label.literal(Long.toString(lines));
    }

    static String trim(double value, int decimals) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.scale() < 0 ? rounded.setScale(0).toPlainString() : rounded.toPlainString();
    }
}
