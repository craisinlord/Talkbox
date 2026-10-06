package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import java.util.List;

public record ItemsReceived(List<ReceivedItem> items, int more) implements ClientboundMessage {
    public static final int MAX_ITEMS = 16;
    public static final int MAX_NAME_CHARS = 256;
    public static final int MAX_COUNT = 1_000_000;

    public ItemsReceived {
        items = List.copyOf(items);
        if (items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new IllegalArgumentException("items size " + items.size() + " outside 1.." + MAX_ITEMS);
        }
        if (more < 0 || more > MAX_COUNT) {
            throw new IllegalArgumentException("more " + more + " outside 0.." + MAX_COUNT);
        }
    }

    public static ItemsReceived read(ByteReader in) throws MalformedMessageException {
        try {
            List<ReceivedItem> items = in.readList(MAX_ITEMS, ItemsReceived::readItem);
            return new ItemsReceived(items, in.readUnsignedVarInt(MAX_COUNT));
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    private static ReceivedItem readItem(ByteReader in) throws MalformedMessageException {
        return new ReceivedItem(in.readId(), in.readUnsignedVarInt(MAX_COUNT), in.readNullableString(MAX_NAME_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeList(items, MAX_ITEMS, (o, item) -> o.writeId(item.item())
                .writeUnsignedVarInt(Math.min(MAX_COUNT, item.count()), MAX_COUNT)
                .writeNullableString(item.nameKeyOrText(), MAX_NAME_CHARS));
        out.writeUnsignedVarInt(more, MAX_COUNT);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onItemsReceived(this);
    }
}
