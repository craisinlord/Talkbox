package com.craisinlord.talkbox.forge.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.EditorResourceReload;
import com.craisinlord.talkbox.client.camera.CameraTilt;
import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.client.entity.TalkboxNpcRenderer;
import com.craisinlord.talkbox.core.sequence.client.CameraPose;
import com.craisinlord.talkbox.core.sequence.client.CinematicFrame;
import com.craisinlord.talkbox.forge.ForgeNetwork;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.Input;
import net.minecraft.commands.Commands;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;

public final class TalkboxForgeClient {
    private static final CameraTilt TILT = new CameraTilt();

    private TalkboxForgeClient() {}

    public static void init(IEventBus modBus) {
        EditorResourceReload.install();
        TalkboxClient.initClient();
        TalkboxClient.state().platform().setServerSender(frame -> ForgeNetwork.sendToServer(new TalkboxPayload(frame)));
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory((minecraft, parent) -> TalkboxClient.createSettingsScreen(parent)));
        modBus.addListener(TalkboxForgeClient::onRegisterKeys);
        modBus.addListener(TalkboxForgeClient::onRegisterReloadListeners);
        modBus.addListener(TalkboxForgeClient::onRegisterRenderers);
        IEventBus bus = MinecraftForge.EVENT_BUS;
        bus.addListener(TalkboxForgeClient::onClientTick);
        bus.addListener(TalkboxForgeClient::onRegisterClientCommands);
        bus.addListener(TalkboxForgeClient::onRenderTick);
        bus.addListener(TalkboxForgeClient::onComputeFov);
        bus.addListener(TalkboxForgeClient::onCameraAngles);
        bus.addListener(TalkboxForgeClient::onRenderHand);
        bus.addListener(TalkboxForgeClient::onMovementInput);
        bus.addListener(TalkboxForgeClient::onRenderLevel);
        bus.addListener(TalkboxForgeClient::onRenderGuiPre);
        bus.addListener(TalkboxForgeClient::onRenderGuiPost);
        bus.addListener(TalkboxForgeClient::onLoggingOut);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        for (KeyMapping mapping : TalkboxClient.state().keys().all()) {
            event.register(mapping);
        }
    }

    private static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(TalkboxClient.createReloadListener());
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TalkboxObjects.npcEntityType(), TalkboxNpcRenderer::new);
    }

    private static void onRegisterClientCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(TalkboxClient.SETTINGS_COMMAND).executes(context -> {
            TalkboxClient.requestSettings();
            return 1;
        }));
    }

    private static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            TalkboxClient.onClientTick();
        }
    }

    private static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            TalkboxClient.onRenderFrame(event.renderTickTime);
        }
    }

    private static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!TalkboxClient.ready()) {
            return;
        }
        McCinematicView view = TalkboxClient.state().cinematicView();
        if (event.usedConfiguredFov() && view.controlsCamera()) {
            CameraPose pose = view.frame().camera();
            if (pose.hasFov()) {
                event.setFOV(pose.fov());
                return;
            }
        }
        double original = event.getFOV();
        double adjusted = TalkboxClient.state().camera().applyFov(original);
        if (adjusted != original) {
            event.setFOV(adjusted);
        }
    }

    private static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!TalkboxClient.ready()) {
            return;
        }
        McCinematicView view = TalkboxClient.state().cinematicView();
        if (!view.controlsCamera() && view.shakes()) {
            CinematicFrame frame = view.frame();
            event.setYaw(event.getYaw() + frame.shakeYaw());
            event.setPitch(event.getPitch() + frame.shakePitch());
        }
        float roll = TILT.apply(view, TalkboxClient.state().camera());
        if (roll != 0f) {
            event.setRoll(event.getRoll() + roll);
        }
    }

    private static void onRenderHand(RenderHandEvent event) {
        if (TalkboxClient.ready() && TalkboxClient.state().hidesHand()) {
            event.setCanceled(true);
        }
    }

    private static void onMovementInput(MovementInputUpdateEvent event) {
        if (TalkboxClient.ready() && TalkboxClient.state().cinematicView().locksPlayer()) {
            Input input = event.getInput();
            input.forwardImpulse = 0f;
            input.leftImpulse = 0f;
            input.up = false;
            input.down = false;
            input.left = false;
            input.right = false;
            input.jumping = false;
            input.shiftKeyDown = false;
        }
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            TalkboxClient.onRenderWorld(event.getPoseStack());
        }
    }

    private static void onRenderGuiPre(RenderGuiEvent.Pre event) {
        if (TalkboxClient.ready() && TalkboxClient.state().hud().hidden()) {
            TalkboxClient.onRenderOverlays(event.getGuiGraphics());
            event.setCanceled(true);
        }
    }

    private static void onRenderGuiPost(RenderGuiEvent.Post event) {
        TalkboxClient.onRenderHud(event.getGuiGraphics());
        TalkboxClient.onRenderOverlays(event.getGuiGraphics());
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TalkboxClient.onDisconnect();
    }
}
