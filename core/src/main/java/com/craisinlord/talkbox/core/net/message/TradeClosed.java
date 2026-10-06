package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record TradeClosed(UUID sessionId, int seq) implements ServerboundMessage, SessionScoped {
    public TradeClosed {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
    }

    public static TradeClosed read(ByteReader in) throws MalformedMessageException {
        return new TradeClosed(in.readUuid(), in.readUnsignedVarInt(Integer.MAX_VALUE));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.DIALOGUE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onTradeClosed(sender, this);
    }
}
