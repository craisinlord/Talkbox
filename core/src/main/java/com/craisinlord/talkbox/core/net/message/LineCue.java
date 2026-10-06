package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record LineCue(UUID sessionId, int seq, int reached) implements ServerboundMessage, SessionScoped {
    public LineCue {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        if (reached < 1 || reached > NetLimits.MAX_LINE_CUES) {
            throw new IllegalArgumentException("reached " + reached + " outside 1.." + NetLimits.MAX_LINE_CUES);
        }
    }

    public static LineCue read(ByteReader in) throws MalformedMessageException {
        UUID session = in.readUuid();
        int seq = in.readUnsignedVarInt(Integer.MAX_VALUE);
        int reached = in.readUnsignedVarInt(NetLimits.MAX_LINE_CUES);
        if (reached < 1) {
            throw new MalformedMessageException("reached must be at least 1");
        }
        return new LineCue(session, seq, reached);
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeUnsignedVarInt(reached, NetLimits.MAX_LINE_CUES);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.SEQUENCE;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onLineCue(sender, this);
    }
}
