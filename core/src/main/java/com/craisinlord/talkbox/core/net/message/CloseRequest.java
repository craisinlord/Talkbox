package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record CloseRequest(UUID sessionId) implements ServerboundMessage, SessionScoped {
    public CloseRequest {
        Objects.requireNonNull(sessionId, "sessionId");
    }

    public static CloseRequest read(ByteReader in) throws MalformedMessageException {
        return new CloseRequest(in.readUuid());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.DIALOGUE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onCloseRequest(sender, this);
    }
}
