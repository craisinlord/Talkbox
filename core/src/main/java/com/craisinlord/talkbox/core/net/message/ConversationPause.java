package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record ConversationPause(UUID sessionId, boolean paused) implements ClientboundMessage, SessionScoped {
    public ConversationPause {
        Objects.requireNonNull(sessionId, "sessionId");
    }

    public static ConversationPause read(ByteReader in) throws MalformedMessageException {
        return new ConversationPause(in.readUuid(), in.readBoolean());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeBoolean(paused);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onConversationPause(this);
    }
}
