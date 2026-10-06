package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record CloseConversation(UUID sessionId, CloseReason reason) implements ClientboundMessage, SessionScoped {
    public CloseConversation {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(reason, "reason");
    }

    public static CloseConversation read(ByteReader in) throws MalformedMessageException {
        return new CloseConversation(in.readUuid(), in.readEnum(CloseReason.class));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeEnum(reason);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onCloseConversation(this);
    }
}
