package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record Advance(UUID sessionId, int seq) implements ServerboundMessage, Sequenced {
    public Advance {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
    }

    public static Advance read(ByteReader in) throws MalformedMessageException {
        return new Advance(in.readUuid(), in.readUnsignedVarInt(Integer.MAX_VALUE));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
    }

    @Override
    public boolean answers(PromptKind kind) {
        return kind == PromptKind.LINE;
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.DIALOGUE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onAdvance(sender, this);
    }
}
