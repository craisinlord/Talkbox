package com.craisinlord.talkbox.mc.net;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.net.frame.FrameLimits;
import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;

public final class TalkboxNetwork {
    private static final int MAX_SERVERBOUND_BYTES = FrameLimits.defaults().maxServerboundFrameBytes();
    private static final int MAX_CLIENTBOUND_BYTES = TalkboxPayload.MAX_BYTES;

    private static volatile Consumer<byte[]> clientReceiver;

    private TalkboxNetwork() {}

    public static void registerClientReceiver(Consumer<byte[]> receiver) {
        clientReceiver = receiver;
    }

    public static void dispatchClientbound(byte[] frame) {
        Consumer<byte[]> receiver = clientReceiver;
        if (receiver == null) {
            Talkbox.LOGGER.debug("Dropped {} byte Talkbox frame: no client receiver registered", frame.length);
            return;
        }
        receiver.accept(frame);
    }

    public static void receiveServerbound(ServerPlayer player, byte[] frame) {
        if (frame.length > MAX_SERVERBOUND_BYTES) {
            Talkbox.LOGGER.debug("Dropped oversized Talkbox frame ({} bytes) from {}", frame.length, player.getGameProfile().getName());
            return;
        }
        Talkbox.runtime().onPayload(player, frame);
    }

    public static boolean send(ServerPlayer player, byte[] frame) {
        if (frame.length > MAX_CLIENTBOUND_BYTES) {
            Talkbox.LOGGER.warn("Refused to send oversized Talkbox frame ({} bytes) to {}", frame.length, player.getGameProfile().getName());
            return false;
        }
        Talkbox.runtime().loader().sendToPlayer(player, new TalkboxPayload(frame));
        return true;
    }
}
