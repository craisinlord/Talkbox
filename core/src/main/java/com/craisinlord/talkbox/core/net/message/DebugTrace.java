package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record DebugTrace(UUID sessionId, String text) implements ClientboundMessage, SessionScoped {
    public static final UUID CONTROL_SESSION = new UUID(0L, 0L);
    public static final String CONTROL_ENABLED = "debug:on";
    public static final String CONTROL_DISABLED = "debug:off";

    public DebugTrace {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(text, "text");
    }

    public static DebugTrace control(boolean enabled) {
        return new DebugTrace(CONTROL_SESSION, enabled ? CONTROL_ENABLED : CONTROL_DISABLED);
    }

    public boolean isControl() {
        return CONTROL_SESSION.equals(sessionId) && (CONTROL_ENABLED.equals(text) || CONTROL_DISABLED.equals(text));
    }

    public boolean controlEnabled() {
        return isControl() && CONTROL_ENABLED.equals(text);
    }

    public static DebugTrace read(ByteReader in) throws MalformedMessageException {
        return new DebugTrace(in.readUuid(), in.readString(NetLimits.MAX_DEBUG_TRACE_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeString(text, NetLimits.MAX_DEBUG_TRACE_CHARS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onDebugTrace(this);
    }
}
