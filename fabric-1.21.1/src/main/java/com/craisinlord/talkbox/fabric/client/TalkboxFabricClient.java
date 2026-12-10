package com.craisinlord.talkbox.fabric.client;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.EditorResourceReload;
import com.craisinlord.talkbox.client.entity.TalkboxNpcRenderer;
import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.server.packs.PackType;

public final class TalkboxFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EditorResourceReload.install();
        TalkboxClient.initClient();
        TalkboxClient.state().platform().setServerSender(TalkboxFabricClient::sendToServer);
        ClientPlayNetworking.registerGlobalReceiver(TalkboxPayload.TYPE,
                (payload, context) -> TalkboxNetwork.dispatchClientbound(payload.data()));
        for (KeyMapping mapping : TalkboxClient.state().keys().all()) {
            KeyBindingHelper.registerKeyBinding(mapping);
        }
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> Talkbox.freeze());
        ClientTickEvents.END_CLIENT_TICK.register(client -> TalkboxClient.onClientTick());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommandManager.literal(TalkboxClient.SETTINGS_COMMAND).executes(context -> {
                    TalkboxClient.requestSettings();
                    return 1;
                })));
        // we recieve this on netty and Minecraft.disconnect can drop the queued task, tick() resets too if it does
        // TODO maybe hook disconnect directly
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(TalkboxClient::onDisconnect));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new FabricClientContentReloadListener());
        EntityRendererRegistry.register(TalkboxObjects.npcEntityType(), TalkboxNpcRenderer::new);
        WorldRenderEvents.AFTER_ENTITIES.register(context -> TalkboxClient.onRenderWorld(new PoseStack()));
    }

    private static void sendToServer(byte[] frame) {
        if (ClientPlayNetworking.canSend(TalkboxPayload.TYPE)) {
            ClientPlayNetworking.send(new TalkboxPayload(frame));
        }
    }
}
