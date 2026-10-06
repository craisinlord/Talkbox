package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record SubmitInput(UUID sessionId, int seq, String text) implements ServerboundMessage, Sequenced {
    public SubmitInput {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(text, "text");
    }

    public static SubmitInput read(ByteReader in) throws MalformedMessageException {
        return new SubmitInput(in.readUuid(), in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_INPUT_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeString(text, NetLimits.MAX_INPUT_CHARS);
    }

    @Override
    public boolean answers(PromptKind kind) {
        return kind == PromptKind.INPUT;
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.INPUT;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onSubmitInput(sender, this);
    }
}
