package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ShowLine(
        UUID sessionId,
        int seq,
        String lineRef,
        TbId speakerId,
        String markup,
        String translateKey,
        String mood,
        TbId voiceClip,
        boolean seenBefore,
        String nameOverride,
        String nameKey,
        List<TextValue> values) implements ClientboundMessage, Prompt {
    public ShowLine {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(lineRef, "lineRef");
        Objects.requireNonNull(speakerId, "speakerId");
        Objects.requireNonNull(markup, "markup");
        Objects.requireNonNull(mood, "mood");
        values = TextValues.checked(values);
    }

    public ShowLine(UUID sessionId, int seq, String lineRef, TbId speakerId, String markup, String translateKey, String mood,
            TbId voiceClip, boolean seenBefore, String nameOverride) {
        this(sessionId, seq, lineRef, speakerId, markup, translateKey, mood, voiceClip, seenBefore, nameOverride, null, List.of());
    }

    public boolean isTranslated() {
        return translateKey != null;
    }

    public static ShowLine read(ByteReader in) throws MalformedMessageException {
        return new ShowLine(
                in.readUuid(),
                in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_LINE_REF_CHARS),
                in.readId(),
                in.readString(NetLimits.MAX_MARKUP_CHARS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                in.readString(NetLimits.MAX_MOOD_CHARS),
                in.readNullableId(),
                in.readBoolean(),
                in.readNullableString(NetLimits.MAX_NAME_CHARS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                TextValues.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeString(lineRef, NetLimits.MAX_LINE_REF_CHARS);
        out.writeId(speakerId);
        out.writeString(markup, NetLimits.MAX_MARKUP_CHARS);
        out.writeNullableString(translateKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeString(mood, NetLimits.MAX_MOOD_CHARS);
        out.writeNullableId(voiceClip);
        out.writeBoolean(seenBefore);
        out.writeNullableString(nameOverride, NetLimits.MAX_NAME_CHARS);
        out.writeNullableString(nameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        TextValues.write(out, values);
    }

    @Override
    public PromptKind promptKind() {
        return PromptKind.LINE;
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onShowLine(this);
    }
}
