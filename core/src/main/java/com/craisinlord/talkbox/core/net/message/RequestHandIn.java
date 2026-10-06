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

public record RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count, String promptKey,
        TbId speakerId, String speakerName, String speakerNameKey, List<TextValue> values)
        implements ClientboundMessage, Prompt {
    public RequestHandIn {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(prompt, "prompt");
        Objects.requireNonNull(itemId, "itemId");
        Checks.range(count, 1, NetLimits.MAX_HAND_IN_COUNT, "count");
        values = TextValues.checked(values);
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count) {
        this(sessionId, seq, prompt, itemId, isTag, count, null, null, null, null, List.of());
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count, String promptKey) {
        this(sessionId, seq, prompt, itemId, isTag, count, promptKey, null, null, null, List.of());
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count, String promptKey, TbId speakerId) {
        this(sessionId, seq, prompt, itemId, isTag, count, promptKey, speakerId, null, null, List.of());
    }

    public static RequestHandIn read(ByteReader in) throws MalformedMessageException {
        return new RequestHandIn(
                in.readUuid(),
                in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_PROMPT_CHARS),
                in.readId(),
                in.readBoolean(),
                in.readUnsignedVarInt(NetLimits.MAX_HAND_IN_COUNT),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                in.readNullableId(),
                in.readNullableString(NetLimits.MAX_NAME_CHARS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                TextValues.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeString(prompt, NetLimits.MAX_PROMPT_CHARS);
        out.writeId(itemId);
        out.writeBoolean(isTag);
        out.writeVarInt(count);
        out.writeNullableString(promptKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableId(speakerId);
        out.writeNullableString(speakerName, NetLimits.MAX_NAME_CHARS);
        out.writeNullableString(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        TextValues.write(out, values);
    }

    @Override
    public PromptKind promptKind() {
        return PromptKind.HAND_IN;
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onRequestHandIn(this);
    }
}
