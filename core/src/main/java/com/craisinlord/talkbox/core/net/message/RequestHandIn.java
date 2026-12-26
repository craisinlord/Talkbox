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

public record RequestHandIn(UUID sessionId, int seq, String prompt, List<Item> items, String promptKey,
        TbId speakerId, String speakerName, String speakerNameKey, List<TextValue> values)
        implements ClientboundMessage, Prompt {
    public RequestHandIn {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        Objects.requireNonNull(prompt, "prompt");
        items = List.copyOf(Objects.requireNonNull(items, "items"));
        Checks.range(items.size(), 1, NetLimits.MAX_HAND_IN_ITEMS, "items");
        values = TextValues.checked(values);
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count) {
        this(sessionId, seq, prompt, List.of(new Item(itemId, isTag, count)), null, null, null, null, List.of());
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count, String promptKey) {
        this(sessionId, seq, prompt, List.of(new Item(itemId, isTag, count)), promptKey, null, null, null, List.of());
    }

    public RequestHandIn(UUID sessionId, int seq, String prompt, TbId itemId, boolean isTag, int count, String promptKey, TbId speakerId) {
        this(sessionId, seq, prompt, List.of(new Item(itemId, isTag, count)), promptKey, speakerId, null, null, List.of());
    }

    public static RequestHandIn read(ByteReader in) throws MalformedMessageException {
        return new RequestHandIn(
                in.readUuid(),
                in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readString(NetLimits.MAX_PROMPT_CHARS),
                in.readList(NetLimits.MAX_HAND_IN_ITEMS, Item::read),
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
        out.writeList(items, NetLimits.MAX_HAND_IN_ITEMS, (o, item) -> item.write(o));
        out.writeNullableString(promptKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableId(speakerId);
        out.writeNullableString(speakerName, NetLimits.MAX_NAME_CHARS);
        out.writeNullableString(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        TextValues.write(out, values);
    }

    public int totalCount() {
        long total = 0;
        for (Item item : items) {
            total += item.count();
        }
        return (int) Math.min(NetLimits.MAX_HAND_IN_COUNT, total);
    }

    @Override
    public PromptKind promptKind() {
        return PromptKind.HAND_IN;
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onRequestHandIn(this);
    }

    public record Item(TbId itemId, boolean isTag, int count, int stored) {
        public Item {
            Objects.requireNonNull(itemId, "itemId");
            Checks.range(count, 1, NetLimits.MAX_HAND_IN_COUNT, "count");
            Checks.range(stored, 0, NetLimits.MAX_HAND_IN_COUNT, "stored");
        }

        public Item(TbId itemId, boolean isTag, int count) {
            this(itemId, isTag, count, 0);
        }

        static Item read(ByteReader in) throws MalformedMessageException {
            return new Item(in.readId(), in.readBoolean(), in.readUnsignedVarInt(NetLimits.MAX_HAND_IN_COUNT),
                    in.readUnsignedVarInt(NetLimits.MAX_HAND_IN_COUNT));
        }

        void write(ByteWriter out) {
            out.writeId(itemId);
            out.writeBoolean(isTag);
            out.writeVarInt(count);
            out.writeVarInt(stored);
        }
    }
}
