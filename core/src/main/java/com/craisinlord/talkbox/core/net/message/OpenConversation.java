package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record OpenConversation(
        UUID sessionId,
        Integer npcEntityHandle,
        List<TbId> speakerIds,
        TbId themeId,
        TbId cameraPreset,
        Float fovOverride,
        boolean pauseSingleplayer) implements ClientboundMessage, SessionScoped {
    public OpenConversation {
        Objects.requireNonNull(sessionId, "sessionId");
        speakerIds = List.copyOf(speakerIds);
        Objects.requireNonNull(cameraPreset, "cameraPreset");
        if (fovOverride != null && !(fovOverride > 0.0f && fovOverride < 180.0f)) {
            throw new IllegalArgumentException("fovOverride " + fovOverride + " outside (0, 180)");
        }
    }

    public static OpenConversation read(ByteReader in) throws MalformedMessageException {
        return new OpenConversation(
                in.readUuid(),
                in.readNullable(ByteReader::readSignedVarInt),
                in.readList(NetLimits.MAX_SPEAKERS, ByteReader::readId),
                in.readNullable(ByteReader::readId),
                in.readId(),
                in.readNullable(ByteReader::readFiniteFloat),
                in.readBoolean());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeNullable(npcEntityHandle, ByteWriter::writeSignedVarInt);
        out.writeList(speakerIds, NetLimits.MAX_SPEAKERS, ByteWriter::writeId);
        out.writeNullable(themeId, ByteWriter::writeId);
        out.writeId(cameraPreset);
        out.writeNullable(fovOverride, ByteWriter::writeFloat);
        out.writeBoolean(pauseSingleplayer);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onOpenConversation(this);
    }
}
