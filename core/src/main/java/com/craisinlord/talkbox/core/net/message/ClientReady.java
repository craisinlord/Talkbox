package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.Protocol;
import com.craisinlord.talkbox.core.net.ProtocolCheck;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.UUID;

public record ClientReady(int protocolVersion) implements ServerboundMessage {
    public static ClientReady current() {
        return new ClientReady(Protocol.PROTOCOL_VERSION);
    }

    public ProtocolCheck check() {
        return Protocol.check(protocolVersion);
    }

    public static ClientReady read(ByteReader in) throws MalformedMessageException {
        return new ClientReady(in.readSignedVarInt());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeSignedVarInt(protocolVersion);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.HANDSHAKE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onClientReady(sender, this);
    }
}
