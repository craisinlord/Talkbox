package com.craisinlord.talkbox.client;

import com.craisinlord.talkbox.client.camera.ConversationCamera;
import com.craisinlord.talkbox.client.cinematic.CinematicOverlay;
import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.client.entity.NpcDisguiseCache;
import com.craisinlord.talkbox.client.entity.NpcFacingSync;
import com.craisinlord.talkbox.client.entity.NpcLookSync;
import com.craisinlord.talkbox.client.entity.NpcModels;
import com.craisinlord.talkbox.client.entity.NpcSkinCache;
import com.craisinlord.talkbox.client.input.TalkboxKeyMappings;
import com.craisinlord.talkbox.client.platform.McClientPlatform;
import com.craisinlord.talkbox.client.platform.McClientUi;
import com.craisinlord.talkbox.client.platform.McGlyphMetrics;
import com.craisinlord.talkbox.client.render.DrawListRenderer;
import com.craisinlord.talkbox.client.render.FontStyles;
import com.craisinlord.talkbox.client.render.TbGraphics;
import com.craisinlord.talkbox.client.screen.ConversationIntents;
import com.craisinlord.talkbox.client.screen.ConversationView;
import com.craisinlord.talkbox.client.screen.DebugOverlay;
import com.craisinlord.talkbox.client.screen.QuestTracker;
import com.craisinlord.talkbox.client.screen.ScreenServices;
import com.craisinlord.talkbox.client.sound.TalkboxSoundPlayer;
import com.craisinlord.talkbox.client.world.WorldOverlayRenderer;
import com.craisinlord.talkbox.core.client.HandshakeStatus;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.camera.CameraSettings;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Util;

public final class TalkboxClientState {
    private final FontStyles styles = new FontStyles();
    private final McGlyphMetrics metrics = new McGlyphMetrics(styles);
    private final TalkboxKeyMappings keys = new TalkboxKeyMappings();
    private final HudVisibility hud = new HudVisibility();
    private final TalkboxSoundPlayer sounds = new TalkboxSoundPlayer();
    private final NpcSkinCache skins = new NpcSkinCache();
    private final NpcDisguiseCache disguises = new NpcDisguiseCache();
    private final NpcModels models;
    private final NpcLookSync npcLooks = new NpcLookSync();
    private final NpcFacingSync npcFacings = new NpcFacingSync();
    private final McCinematicView cinematicView = new McCinematicView();
    private final DrawListRenderer overlayText = new DrawListRenderer(styles, metrics);
    private final ConversationCamera camera;
    private final McClientUi ui;
    private final McClientPlatform platform;
    private final ScreenServices screenServices;
    private final TalkboxClientController controller;
    private final QuestTracker tracker;
    private final CinematicOverlay cinematicOverlay;
    private final DebugOverlay debugOverlay;
    private final WorldOverlayRenderer worldOverlay;
    private Supplier<CameraSettings> cameraSettings = () -> CameraSettings.DEFAULT;
    private ClientHooks hooks = ClientHooks.NONE;
    private ClientInputSink inputSink = ClientInputSink.NONE;
    private float partialTick;
    private boolean settingsRequested;
    private boolean controllerSkipHeld;

    public TalkboxClientState() {
        camera = new ConversationCamera(() -> cameraSettings.get(), Util::getMillis);
        ui = new McClientUi(camera, cinematicView, this::screenServices);
        platform = new McClientPlatform(metrics, ui, sounds);
        screenServices = new ScreenServices(styles, metrics, keys, hud, ui::pauseRequested);
        controller = new TalkboxClientController(platform, platform::playerName);
        models = new NpcModels(controller, platform::isVoicePlaying);
        controller.setSessionReset(this::reset);
        metrics.bindFonts(controller.content()::fontExtents);
        tracker = new QuestTracker(controller);
        ui.bindController(controller, platform);
        cinematicOverlay = new CinematicOverlay(controller, platform, keys, overlayText, metrics);
        debugOverlay = new DebugOverlay(controller);
        worldOverlay = new WorldOverlayRenderer(controller, metrics, new DrawListRenderer(styles, metrics), platform::nowMillis);
    }

    public void bind(ClientHooks hooks, ClientInputSink inputSink) {
        this.hooks = Objects.requireNonNull(hooks, "hooks");
        this.inputSink = Objects.requireNonNull(inputSink, "inputSink");
    }

    public void bindConversation(ConversationView view, ConversationIntents intents) {
        ui.bindConversation(view, intents);
    }

    public void setCameraSettings(Supplier<CameraSettings> settings) {
        this.cameraSettings = Objects.requireNonNull(settings, "settings");
    }

    public void tick() {
        if (controller.handshakeStatus() != HandshakeStatus.WAITING && Minecraft.getInstance().getConnection() == null) {
            reset();
        }
        if (settingsRequested) {
            settingsRequested = false;
            ui.openSettings(null);
        }
        keys.poll(inputSink);
        sounds.tick(ui.isConversationScreenOpen());
        disguises.tick(Minecraft.getInstance().level);
        models.tick(Minecraft.getInstance().level);
        debugOverlay.tick();
        hooks.onClientTick();
    }

    public void renderFrame(float partialTick) {
        this.partialTick = partialTick;
        disguises.nextFrame();
        npcLooks.sync(controller.npcLooks());
        npcFacings.sync(controller.facingTurns(), platform.nowMillis(), partialTick);
        npcFacings.restLegs(controller.conversation());
        camera.onFrame(partialTick);
        cinematicView.setPartialTick(partialTick);
        if (controller.cinematic().isActive()) {
            controller.setSkipHeld(keys.skipHeld() || controllerSkipHeld);
        } else {
            controllerSkipHeld = false;
        }
        CinematicFrame frame = controller.cinematicFrame();
        if (!frame.active()) {
            cinematicView.reset();
        }
        hud.setCinematicHidden(frame.active() && frame.hideHud());
        hooks.onRenderFrame(partialTick);
    }

    public void submitWorld(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        worldOverlay.submit(pose, collector, camera, partialTick);
    }

    public void renderOverlays(TbGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        cinematicOverlay.render(graphics, minecraft.font, cinematicView.frame());
        debugOverlay.render(graphics, minecraft.font);
    }

    public void receive(byte[] frame) {
        hooks.onPayload(frame);
    }

    public void reset() {
        hooks.onDisconnect();
        camera.releaseImmediately();
        ui.reset();
        sounds.stopAll();
        skins.clear();
        disguises.clear();
        models.clear();
        npcLooks.clear();
        styles.clear();
        cinematicOverlay.clear();
        hud.setHidden(false);
        hud.setCinematicHidden(false);
        controllerSkipHeld = false;
    }

    public void requestSettings() {
        settingsRequested = true;
    }

    public boolean hidesHand() {
        return cinematicView.hidesHand() || controller.hidesHand();
    }

    public void setControllerSkipHeld(boolean held) {
        controllerSkipHeld = held;
    }

    public ScreenServices screenServices() {
        return screenServices;
    }

    public TalkboxClientController controller() {
        return controller;
    }

    public void renderHud(TbGraphics graphics) {
        if (!hud.hidden()) {
            tracker.render(graphics);
        }
    }

    public McClientPlatform platform() {
        return platform;
    }

    public McClientUi ui() {
        return ui;
    }

    public ConversationCamera camera() {
        return camera;
    }

    public McCinematicView cinematicView() {
        return cinematicView;
    }

    public TalkboxKeyMappings keys() {
        return keys;
    }

    public HudVisibility hud() {
        return hud;
    }

    public NpcSkinCache skins() {
        return skins;
    }

    public NpcDisguiseCache disguises() {
        return disguises;
    }

    public NpcModels models() {
        return models;
    }

    public ClientHooks hooks() {
        return hooks;
    }
}
