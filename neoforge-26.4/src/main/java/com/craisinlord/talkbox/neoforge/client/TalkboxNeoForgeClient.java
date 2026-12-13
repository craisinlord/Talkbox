package com.craisinlord.talkbox.neoforge.client;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.EditorResourceReload;
import com.craisinlord.talkbox.client.entity.TalkboxNpcRenderer;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

@Mod(value = Talkbox.MOD_ID, dist = Dist.CLIENT)
public final class TalkboxNeoForgeClient {
    private static final Identifier CLIENT_CONTENT_LISTENER = Identifier.fromNamespaceAndPath(Talkbox.MOD_ID, "client_content");

    public TalkboxNeoForgeClient(IEventBus modBus, ModContainer container) {
        EditorResourceReload.install();
        TalkboxClient.initClient();
        TalkboxClient.state().platform().setServerSender(frame -> ClientPacketDistributor.sendToServer(new TalkboxPayload(frame)));
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> TalkboxClient.createSettingsScreen(parent));
        modBus.addListener(TalkboxNeoForgeClient::onRegisterKeys);
        modBus.addListener(TalkboxNeoForgeClient::onRegisterReloadListeners);
        modBus.addListener(TalkboxNeoForgeClient::onClientSetup);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onClientTick);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onRegisterClientCommands);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(TalkboxNeoForgeClient::onSubmitGeometry);
    }

    private static void onSubmitGeometry(SubmitCustomGeometryEvent event) {
        TalkboxClient.onSubmitWorld(event.getPoseStack(), event.getSubmitNodeCollector(),
                event.getLevelRenderState().cameraRenderState);
    }

    private static void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.registerCategory(TalkboxClient.state().keys().category());
        for (KeyMapping mapping : TalkboxClient.state().keys().all()) {
            event.register(mapping);
        }
    }

    private static void onRegisterReloadListeners(AddClientReloadListenersEvent event) {
        event.addListener(CLIENT_CONTENT_LISTENER, TalkboxClient.createReloadListener());
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        EntityRendererProvider<TalkboxNpcEntity> provider = TalkboxNpcRenderer::new;
        event.enqueueWork(() -> Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                BuiltInRegistries.ENTITY_TYPE.getKey(TalkboxObjects.npcEntityType()), provider));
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

    private static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TalkboxClient.onDisconnect();
    }
}
