package com.craisinlord.talkbox.core.bark.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

public record BarkClear(NpcHandle npc) implements BarkPayload {
    public BarkClear {
        Objects.requireNonNull(npc, "npc");
    }

    public static BarkClear read(ByteReader in) throws MalformedMessageException {
        return new BarkClear(BarkPayload.readHandle(in));
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
    }
}
