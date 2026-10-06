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

public record RequestInput(UUID sessionId, int seq, String prompt, int maxLength, String promptKey, TbId speakerId, String speakerName,
        String speakerNameKey, List<TextValue> values)
        implements ClientboundMessage, Prompt {
    public RequestInput {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(prompt, "prompt");
        Checks.range(maxLength, 1, NetLimits.MAX_INPUT_CHARS, "maxLength");
        values = TextValues.checked(values);
    }

    public RequestInput(UUID sessionId, int seq, String prompt, int maxLength) {
        this(sessionId, seq, prompt, maxLength, null, null, null, null, List.of());
    }

    public RequestInput(UUID sessionId, int seq, String prompt, int maxLength, String promptKey) {
        this(sessionId, seq, prompt, maxLength, promptKey, null, null, null, List.of());
    }

    public RequestInput(UUID sessionId, int seq, String prompt, int maxLength, String promptKey, TbId speakerId) {
        this(sessionId, seq, prompt, maxLength, promptKey, speakerId, null, null, List.of());
    }

    public static RequestInput read(ByteReader in) throws MalformedMessageException {
        return new RequestInput(
                in.readUuid(),
                in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_PROMPT_CHARS),
                in.readUnsignedVarInt(NetLimits.MAX_INPUT_CHARS),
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
        out.writeVarInt(maxLength);
        out.writeNullableString(promptKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableId(speakerId);
        out.writeNullableString(speakerName, NetLimits.MAX_NAME_CHARS);
        out.writeNullableString(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        TextValues.write(out, values);
    }

    @Override
    public PromptKind promptKind() {
        return PromptKind.INPUT;
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onRequestInput(this);
    }
}
