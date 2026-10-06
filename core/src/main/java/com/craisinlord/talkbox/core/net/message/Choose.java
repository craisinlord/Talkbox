package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record Choose(UUID sessionId, int seq, String choiceKey) implements ServerboundMessage, Sequenced {
    public Choose {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(choiceKey, "choiceKey");
    }

    public static Choose read(ByteReader in) throws MalformedMessageException {
        return new Choose(in.readUuid(), in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_CHOICE_KEY_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeString(choiceKey, NetLimits.MAX_CHOICE_KEY_CHARS);
    }

    @Override
    public boolean answers(PromptKind kind) {
        return kind == PromptKind.CHOICES;
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.DIALOGUE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onChoose(sender, this);
    }
}
