package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record SequenceStart(UUID runId, UUID sessionId, TbId sequence, int flags, float letterboxSize) implements SequencePayload {
    public static final int SKIPPABLE = 1;
    public static final int LOCK_PLAYER = 2;
    public static final int HIDE_HUD = 4;
    public static final int LETTERBOX = 8;
    public static final int ALL_FLAGS = SKIPPABLE | LOCK_PLAYER | HIDE_HUD | LETTERBOX;

    public SequenceStart {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(sequence, "sequence");
        flags &= ALL_FLAGS;
        letterboxSize = Float.isFinite(letterboxSize) ? Math.max(0f, Math.min(0.5f, letterboxSize)) : 0f;
    }

    public static int flags(boolean skippable, boolean lockPlayer, boolean hideHud, boolean letterbox) {
        return (skippable ? SKIPPABLE : 0) | (lockPlayer ? LOCK_PLAYER : 0) | (hideHud ? HIDE_HUD : 0) | (letterbox ? LETTERBOX : 0);
    }

    public boolean standalone() {
        return sessionId == null;
    }

    public boolean skippable() {
        return (flags & SKIPPABLE) != 0;
    }

    public boolean lockPlayer() {
        return (flags & LOCK_PLAYER) != 0;
    }

    public boolean hideHud() {
        return (flags & HIDE_HUD) != 0;
    }

    public boolean letterbox() {
        return (flags & LETTERBOX) != 0;
    }

    public static SequenceStart read(ByteReader in) throws MalformedMessageException {
        UUID run = in.readUuid();
        UUID session = SequencePayload.readNullableUuid(in);
        TbId id = in.readId();
        int flags = in.readUnsignedByte();
        if ((flags & ~ALL_FLAGS) != 0) {
            throw new MalformedMessageException("Unknown sequence flags " + flags);
        }
        return new SequenceStart(run, session, id, flags, SequencePayload.readRange(in, 0f, 0.5f));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
        SequencePayload.writeNullableUuid(out, sessionId);
        out.writeId(sequence);
        out.writeByte(flags);
        out.writeFloat(letterboxSize);
    }
}
