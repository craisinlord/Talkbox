package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

public record NpcLookMessage(NpcHandle npc, NpcLook look) implements ClientboundMessage {
    public NpcLookMessage {
        Objects.requireNonNull(npc, "npc");
    }

    public static NpcLookMessage clear(NpcHandle npc) {
        return new NpcLookMessage(npc, null);
    }

    public boolean isClear() {
        return look == null;
    }

    public static NpcLookMessage read(ByteReader in) throws MalformedMessageException {
        return new NpcLookMessage(BarkPayload.readHandle(in), in.readNullable(NpcLook::read));
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
        out.writeNullable(look, (o, value) -> value.write(o));
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onNpcLook(this);
    }
}
