package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.bark.net.BarkPayload;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Objects;

public record NpcEmoteMessage(NpcHandle npc, String emote, int durationTicks) implements ClientboundMessage {
    public NpcEmoteMessage {
        Objects.requireNonNull(npc, "npc");
        emote = emote == null ? "" : emote;
        if (emote.length() > EmoteCatalog.MAX_NAME_CHARS) {
            throw new IllegalArgumentException("emote longer than " + EmoteCatalog.MAX_NAME_CHARS + " chars");
        }
        if (durationTicks < EmoteCatalog.OWN_TICKS || durationTicks > EmoteCatalog.MAX_TICKS) {
            throw new IllegalArgumentException("durationTicks " + durationTicks + " outside " + EmoteCatalog.OWN_TICKS + ".." + EmoteCatalog.MAX_TICKS);
        }
    }

    public static NpcEmoteMessage read(ByteReader in) throws MalformedMessageException {
        NpcHandle npc = BarkPayload.readHandle(in);
        String emote = in.readString(EmoteCatalog.MAX_NAME_CHARS);
        int ticks = in.readUnsignedVarInt(EmoteCatalog.MAX_TICKS);
        try {
            return new NpcEmoteMessage(npc, emote, ticks);
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
        out.writeString(emote, EmoteCatalog.MAX_NAME_CHARS);
        out.writeUnsignedVarInt(durationTicks, EmoteCatalog.MAX_TICKS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onNpcEmote(this);
    }
}
