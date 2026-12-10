package com.craisinlord.talkbox.neoforge.client;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.EditorResourceReload;
import com.craisinlord.talkbox.client.entity.TalkboxNpcRenderer;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.KeyMapping;
import net.minecraft.commands.Commands;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value = Talkbox.MOD_ID, dist = Dist.CLIENT)
public final class TalkboxNeoForgeClient {
    public TalkboxNeoForgeClient(IEventBus modBus, ModContainer container) {
        EditorResourceReload.install();
        TalkboxClient.initClient();
        TalkboxClient.state().platform().setServerSender(frame -> PacketDistributor.sendToServer(new TalkboxPayload(frame)));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> TalkboxClient.createSettingsScreen(parent));
        modBus.addListener(TalkboxNeoForgeClient::onRegisterKeys);
        modBus.addListener(TalkboxNeoForgeClient::onRegisterReloadListeners);
        modBus.addListener(TalkboxNeoForgeClient::onRegisterRenderers);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onRenderLevel);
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

    private static void onClientTick(ClientTickEvent.Post event) {
        TalkboxClient.onClientTick();
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            TalkboxClient.onRenderWorld(new PoseStack());
        }
    }

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TalkboxClient.onDisconnect();
    }
}
