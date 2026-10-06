package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.net.frame.ClientboundSender;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.server.SequenceGuard;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;

final class Outbound {
    private final ServerPlatform platform;
    private final ClientboundSender sender;
    private final SequenceGuard guard;
    private final Predicate<UUID> connected;

    Outbound(ServerPlatform platform, ClientboundSender sender, SequenceGuard guard, Predicate<UUID> connected) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.sender = Objects.requireNonNull(sender, "sender");
        this.guard = Objects.requireNonNull(guard, "guard");
        this.connected = Objects.requireNonNull(connected, "connected");
    }

    List<byte[]> encode(ClientboundMessage message) {
        return sender.encode(message);
    }

    void sendEncoded(UUID player, List<byte[]> frames) {
        if (connected.test(player)) {
            for (byte[] frame : frames) {
                platform.send(player, frame);
            }
        }
    }

    boolean send(UUID player, ClientboundMessage message) {
        if (!connected.test(player)) {
            return false;
        }
        List<byte[]> frames;
        try {
            frames = sender.encode(message);
        } catch (RuntimeException e) {
            platform.log().error("Talkbox could not encode " + message.getClass().getSimpleName() + " for " + player, e);
            return false;
        }
        try {
            guard.observe(player, message);
        } catch (RuntimeException e) {
            platform.log().error("Talkbox sequence guard refused " + message.getClass().getSimpleName() + " for " + player, e);
            return false;
        }
        for (byte[] frame : frames) {
            platform.send(player, frame);
        }
        return true;
    }
}
