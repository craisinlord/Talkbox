package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

public record NpcFacingMessage(NpcHandle npc, Facing facing) implements ClientboundMessage {
    public NpcFacingMessage {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(facing, "facing");
    }

    public static NpcFacingMessage read(ByteReader in) throws MalformedMessageException {
        NpcHandle npc = BarkPayload.readHandle(in);
        return new NpcFacingMessage(npc, new Facing(in.readFiniteFloat(), in.readFiniteFloat(), in.readFiniteFloat()));
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
        out.writeFloat(facing.bodyYaw());
        out.writeFloat(facing.headYaw());
        out.writeFloat(facing.pitch());
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onNpcFacing(this);
    }
}
