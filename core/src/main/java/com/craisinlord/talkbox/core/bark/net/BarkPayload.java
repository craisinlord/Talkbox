package com.craisinlord.talkbox.core.bark.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;

public sealed interface BarkPayload permits BarkShow, BarkClear {
    NpcHandle npc();

    void write(ByteWriter out);

    static void writeHandle(NpcHandle handle, ByteWriter out) {
        out.writeEnum(handle.kind());
        out.writeId(handle.npc());
        out.writeString(handle.handle(), BarkWireLimits.MAX_HANDLE_CHARS);
        out.writeSignedVarInt(handle.networkId());
    }

    static NpcHandle readHandle(ByteReader in) throws MalformedMessageException {
        NpcHandle.Kind kind = in.readEnum(NpcHandle.Kind.class);
        TbId npc = in.readId();
        String handle = in.readString(BarkWireLimits.MAX_HANDLE_CHARS);
        int networkId = in.readSignedVarInt();
        return new NpcHandle(kind, npc, handle, networkId);
    }
}
