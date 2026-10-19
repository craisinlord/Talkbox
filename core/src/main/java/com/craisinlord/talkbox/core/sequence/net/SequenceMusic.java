package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.SequenceEnums.MusicMode;
import java.util.Objects;
import java.util.UUID;

public record SequenceMusic(UUID runId, MusicMode mode, TbId track, int fadeTicks, float volume) implements SequencePayload {
    public SequenceMusic {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(mode, "mode");
        if (mode == MusicMode.PLAY) {
            Objects.requireNonNull(track, "track");
        }
        fadeTicks = Math.max(0, Math.min(SequenceNetLimits.MAX_MUSIC_FADE_TICKS, fadeTicks));
        volume = Float.isFinite(volume) ? Math.max(0f, Math.min(1f, volume)) : 1f;
    }

    public static SequenceMusic read(ByteReader in) throws MalformedMessageException {
        UUID runId = in.readUuid();
        MusicMode mode = in.readEnum(MusicMode.class);
        TbId track = in.readNullableId();
        if (mode == MusicMode.PLAY && track == null) {
            throw new MalformedMessageException("Music play cue without a track");
        }
        int fade = in.readUnsignedVarInt(SequenceNetLimits.MAX_MUSIC_FADE_TICKS);
        float volume = SequencePayload.readUnit(in);
        return new SequenceMusic(runId, mode, track, fade, volume);
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
        out.writeEnum(mode);
        out.writeNullableId(track);
        out.writeUnsignedVarInt(fadeTicks, SequenceNetLimits.MAX_MUSIC_FADE_TICKS);
        out.writeFloat(volume);
    }
}
