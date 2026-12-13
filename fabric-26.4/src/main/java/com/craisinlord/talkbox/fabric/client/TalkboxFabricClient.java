package com.craisinlord.talkbox.fabric.client;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.EditorResourceReload;
import com.craisinlord.talkbox.client.entity.TalkboxNpcRenderer;
import com.craisinlord.talkbox.client.input.TalkboxKeyMappings;
import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import com.craisinlord.talkbox.mc.registry.TalkboxObjects;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.server.packs.PackType;

public final class TalkboxFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EditorResourceReload.install();
        TalkboxClient.initClient();
        TalkboxClient.state().platform().setServerSender(TalkboxFabricClient::sendToServer);
        ClientPlayNetworking.registerGlobalReceiver(TalkboxPayload.TYPE,
                (payload, context) -> TalkboxNetwork.dispatchClientbound(payload.data()));
        KeyMapping.Category.register(TalkboxKeyMappings.CATEGORY_ID);
        for (KeyMapping mapping : TalkboxClient.state().keys().all()) {
            KeyMappingHelper.registerKeyMapping(mapping);
        }
        ClientLifecycleEvents.CLIENT_STARTED.register(client -> Talkbox.freeze());
        ClientTickEvents.END_CLIENT_TICK.register(client -> TalkboxClient.onClientTick());
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> dispatcher.register(
                ClientCommands.literal(TalkboxClient.SETTINGS_COMMAND).executes(context -> {
                    TalkboxClient.requestSettings();
                    return 1;
                })));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(TalkboxClient::onDisconnect));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new FabricClientContentReloadListener());
        EntityRenderers.register(BuiltInClientRegistries.ENTITY_RENDERER, TalkboxObjects.npcEntityType(), TalkboxNpcRenderer::new);
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> TalkboxClient.onSubmitWorld(context.poseStack(),
                context.submitNodeCollector(), context.levelState().cameraRenderState));
    }

    private static void sendToServer(byte[] frame) {
        if (ClientPlayNetworking.canSend(TalkboxPayload.TYPE)) {
            ClientPlayNetworking.send(new TalkboxPayload(frame));
        }
    }
}
