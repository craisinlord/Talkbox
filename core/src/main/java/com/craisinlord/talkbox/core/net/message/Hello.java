package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.Protocol;
import com.craisinlord.talkbox.core.net.ProtocolCheck;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record Hello(int protocolVersion, String modVersion) implements ClientboundMessage, ServerboundMessage {
    public Hello {
        Objects.requireNonNull(modVersion, "modVersion");
    }

    public static Hello current(String modVersion) {
        return new Hello(Protocol.PROTOCOL_VERSION, modVersion);
    }

    public ProtocolCheck check() {
        return Protocol.check(protocolVersion);
    }

    public static Hello read(ByteReader in) throws MalformedMessageException {
        return new Hello(in.readSignedVarInt(), in.readString(NetLimits.MAX_MOD_VERSION_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeSignedVarInt(protocolVersion);
        out.writeString(modVersion, NetLimits.MAX_MOD_VERSION_CHARS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onHello(this);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.HANDSHAKE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onHello(sender, this);
    }
}
