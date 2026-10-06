package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.Direction;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.WireDecoder;
import java.util.Objects;

public record MessageType<T extends Message>(int id, Direction direction, Class<T> type, WireDecoder<T> decoder) {
    public static final int MAX_ID = 1_023;

    public MessageType {
        if (id < 0 || id > MAX_ID) {
            throw new IllegalArgumentException("Message id " + id + " outside 0.." + MAX_ID);
        }
        Objects.requireNonNull(direction, "direction");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(decoder, "decoder");
        if (direction == Direction.CLIENTBOUND && !ClientboundMessage.class.isAssignableFrom(type)) {
            throw new IllegalArgumentException(type.getSimpleName() + " is not clientbound");
        }
        if (direction == Direction.SERVERBOUND && !ServerboundMessage.class.isAssignableFrom(type)) {
            throw new IllegalArgumentException(type.getSimpleName() + " is not serverbound");
        }
    }

    public T decode(ByteReader in) throws MalformedMessageException {
        return decoder.decode(in);
    }
}
