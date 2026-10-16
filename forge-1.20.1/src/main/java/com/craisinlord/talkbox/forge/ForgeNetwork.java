package com.craisinlord.talkbox.forge;

import com.craisinlord.talkbox.mc.net.TalkboxNetwork;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ForgeNetwork {
    private static final String CHANNEL_VERSION = "1";
    private static final int MESSAGE_ID = 0;
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(TalkboxPayload.CHANNEL,
            () -> CHANNEL_VERSION, CHANNEL_VERSION::equals, CHANNEL_VERSION::equals);

    private ForgeNetwork() {}

    public static void register() {
        CHANNEL.registerMessage(MESSAGE_ID, TalkboxPayload.class, TalkboxPayload::encode, TalkboxPayload::decode,
                ForgeNetwork::handle, Optional.empty());
    }

    public static void sendToPlayer(ServerPlayer player, TalkboxPayload payload) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }

    public static void sendToServer(TalkboxPayload payload) {
        CHANNEL.sendToServer(payload);
    }

    private static void handle(TalkboxPayload payload, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        if (context.getDirection().getReceptionSide().isServer()) {
            ServerPlayer sender = context.getSender();
            context.enqueueWork(() -> {
                if (sender != null) {
                    TalkboxNetwork.receiveServerbound(sender, payload.data());
                }
            });
        } else {
            context.enqueueWork(() -> TalkboxNetwork.dispatchClientbound(payload.data()));
        }
        context.setPacketHandled(true);
    }
}
