package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.ClientMusic;
import com.craisinlord.talkbox.core.client.camera.CameraLibrary;
import com.craisinlord.talkbox.core.client.camera.CameraMove;
import com.craisinlord.talkbox.core.client.camera.CameraOrder;
import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.client.camera.CameraTune;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.net.message.OpenConversation;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.platform.ClientUi;
import java.util.function.Supplier;

final class ScreenLifecycle {
    static final TbId NO_CAMERA = CameraPresets.NONE;
    static final int MUSIC_STOP_FADE_TICKS = 20;

    private final ClientPlatform platform;
    private final Supplier<ClientPreferences> preferences;
    private final Supplier<SyncedServerSettings> settings;
    private final Supplier<CameraLibrary> cameras;
    private boolean screenOpened;
    private boolean cameraFocused;
    private final ClientMusic music;
    private boolean pausesWorld;
    private boolean paused;
    private boolean wanted;

    ScreenLifecycle(ClientPlatform platform, Supplier<ClientPreferences> preferences,
            Supplier<SyncedServerSettings> settings, ClientMusic music, Supplier<CameraLibrary> cameras) {
        this.platform = platform;
        this.music = music;
        this.preferences = preferences;
        this.settings = settings;
        this.cameras = cameras;
    }

    void open(OpenConversation message) {
        ClientUi ui = platform.ui();
        if (!ui.isConversationScreenOpen()) {
            ui.openConversationScreen();
        }
        screenOpened = true;
        focus(message.npcEntityHandle(), message.cameraPreset(), CameraTune.NONE, message.fovOverride(), CameraMove.DEFAULT);
        if (message.pauseSingleplayer() && settings.get().pauseSingleplayer() && platform.isSingleplayer()) {
            pausesWorld = true;
            setPaused(true);
        }
    }

    void promptShown() {
        wanted = screenOpened;
        tick();
    }

    void tick() {
        if (wanted && (platform.ui().isConversationScreenOpen() || platform.ui().showConversationScreenAgain())) {
            wanted = false;
        }
    }

    void worldPaused(boolean wanted) {
        if (pausesWorld) {
            setPaused(wanted);
        }
    }

    private void setPaused(boolean value) {
        if (paused != value) {
            platform.setGamePaused(value);
            paused = value;
        }
    }

    void focus(Integer entityHandle, TbId preset, CameraTune tune, Float fovOverride, CameraMove move) {
        ClientPreferences prefs = preferences.get();
        if (entityHandle == null || preset == null || NO_CAMERA.equals(preset) || prefs.disableCameraMotion()) {
            return;
        }
        platform.ui().focusCamera(entityHandle, new CameraOrder(preset, cameras.get().resolve(preset).tuned(tune),
                prefs.disableFovChange() ? null : fovOverride, move));
        cameraFocused = true;
    }

    void playMusic(TbId track, int fadeInTicks) {
        music.play(ClientMusic.Channel.DIALOGUE, track, (float) preferences.get().musicVolume(), fadeInTicks);
    }

    void stopMusic(int fadeOutTicks) {
        music.stop(ClientMusic.Channel.DIALOGUE, fadeOutTicks);
    }

    void close() {
        ClientUi ui = platform.ui();
        if (screenOpened && ui.isConversationScreenOpen()) {
            ui.closeConversationScreen();
        }
        screenOpened = false;
        wanted = false;
        if (cameraFocused) {
            ui.releaseCamera();
            cameraFocused = false;
        }
        setPaused(false);
        pausesWorld = false;
        stopMusic(MUSIC_STOP_FADE_TICKS);
    }

    boolean isCameraFocused() {
        return cameraFocused;
    }

    boolean isPaused() {
        return paused;
    }

    boolean isMusicPlaying() {
        return music.isActive(ClientMusic.Channel.DIALOGUE);
    }
}
