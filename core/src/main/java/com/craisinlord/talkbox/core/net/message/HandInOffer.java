package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record HandInOffer(UUID sessionId, int seq, int offeredCount) implements ServerboundMessage, Sequenced {
    public HandInOffer {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Checks.range(offeredCount, 0, NetLimits.MAX_HAND_IN_COUNT, "offeredCount");
    }

    public static HandInOffer read(ByteReader in) throws MalformedMessageException {
        return new HandInOffer(in.readUuid(), in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readUnsignedVarInt(NetLimits.MAX_HAND_IN_COUNT));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeVarInt(offeredCount);
    }

    @Override
    public boolean answers(PromptKind kind) {
        return kind == PromptKind.HAND_IN;
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.DIALOGUE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onHandInOffer(sender, this);
    }
}
