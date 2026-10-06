package com.craisinlord.talkbox.core.client.settings;

import com.craisinlord.talkbox.core.client.HandshakeStatus;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class ServerSettingsView {
    public static final Label YES = Label.of("talkbox.settings.value.yes", "Yes");
    public static final Label NO = Label.of("talkbox.settings.value.no", "No");
    public static final Label NOT_CONNECTED = Label.of("talkbox.settings.server.not_connected",
            "Join a world to see the settings its Talkbox pack uses.");
    public static final Label READ_ONLY = Label.of("talkbox.settings.server.read_only",
            "Set by the server in config/talkbox/talkbox.json. Read-only here.");

    public record Row(Label label, Label value) {
        public Row {
            Objects.requireNonNull(label, "label");
            Objects.requireNonNull(value, "value");
        }
    }

    private ServerSettingsView() {}

    public static List<Row> rows(boolean connected, HandshakeStatus status, String serverVersion, SyncedServerSettings settings) {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(settings, "settings");
        if (!connected) {
            return List.of();
        }
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(Label.of("talkbox.settings.server.status", "Talkbox on server"), statusLabel(status)));
        if (serverVersion != null && !serverVersion.isEmpty()) {
            rows.add(new Row(Label.of("talkbox.settings.server.version", "Server version"), Label.literal(serverVersion)));
        }
        if (status != HandshakeStatus.READY) {
            return List.copyOf(rows);
        }
        rows.add(new Row(Label.of("talkbox.settings.server.allow_instant_text", "Instant text allowed"),
                yesNo(settings.allowInstantText())));
        rows.add(new Row(Label.of("talkbox.settings.server.allow_skip_cutscenes", "Cutscenes can be skipped"),
                yesNo(settings.allowSkipCutscenes())));
        rows.add(new Row(Label.of("talkbox.settings.server.pause_singleplayer", "Pauses singleplayer"),
                yesNo(settings.pauseSingleplayer())));
        rows.add(new Row(Label.of("talkbox.settings.server.journal", "Quest journal"), yesNo(settings.journal())));
        rows.add(new Row(Label.of("talkbox.settings.server.voice_blips", "Voice blips"), yesNo(settings.voiceBlips())));
        rows.add(new Row(Label.of("talkbox.settings.server.default_theme", "Default theme"),
                Label.literal(settings.defaultTheme().toString())));
        rows.add(new Row(Label.of("talkbox.settings.server.dev_mode", "Developer mode"), yesNo(settings.devMode())));
        return List.copyOf(rows);
    }

    public static Label statusLabel(HandshakeStatus status) {
        return switch (status) {
            case READY -> Label.of("talkbox.settings.server.status.ready", "Connected");
            case MISMATCH -> Label.of("talkbox.settings.server.status.mismatch", "Version mismatch");
            default -> Label.of("talkbox.settings.server.status.waiting", "Not detected");
        };
    }

    public static Label yesNo(boolean value) {
        return value ? YES : NO;
    }
}
