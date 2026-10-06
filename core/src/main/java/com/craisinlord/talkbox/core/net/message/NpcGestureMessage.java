package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

public record NpcGestureMessage(NpcHandle npc, String gesture, int durationTicks) implements ClientboundMessage {
    public NpcGestureMessage {
        Objects.requireNonNull(npc, "npc");
        gesture = gesture == null ? "" : gesture;
        if (gesture.length() > GestureCatalog.MAX_NAME_CHARS) {
            throw new IllegalArgumentException("gesture longer than " + GestureCatalog.MAX_NAME_CHARS + " chars");
        }
        if (durationTicks < 0 || durationTicks > GestureCatalog.MAX_TICKS) {
            throw new IllegalArgumentException("durationTicks " + durationTicks + " outside 0.." + GestureCatalog.MAX_TICKS);
        }
    }

    public static NpcGestureMessage read(ByteReader in) throws MalformedMessageException {
        NpcHandle npc = BarkPayload.readHandle(in);
        String gesture = in.readString(GestureCatalog.MAX_NAME_CHARS);
        int ticks = in.readUnsignedVarInt(GestureCatalog.MAX_TICKS);
        return new NpcGestureMessage(npc, gesture, ticks);
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
        out.writeString(gesture, GestureCatalog.MAX_NAME_CHARS);
        out.writeUnsignedVarInt(durationTicks, GestureCatalog.MAX_TICKS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onNpcGesture(this);
    }
}
