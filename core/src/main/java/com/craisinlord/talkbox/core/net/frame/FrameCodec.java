package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.Direction;
import com.craisinlord.talkbox.core.net.message.Message;
import com.craisinlord.talkbox.core.net.message.MessageRegistry;
import com.craisinlord.talkbox.core.net.message.MessageType;
import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import com.craisinlord.talkbox.core.net.message.StandardMessages;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public final class FrameCodec {
    private final MessageRegistry registry;
    private final FrameLimits limits;

    public FrameCodec(MessageRegistry registry, FrameLimits limits) {
        this.registry = Objects.requireNonNull(registry, "registry");
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    public static FrameCodec standard() {
        return new FrameCodec(StandardMessages.REGISTRY, FrameLimits.defaults());
    }

    public MessageRegistry registry() {
        return registry;
    }

    public FrameLimits limits() {
        return limits;
    }

    public byte[] encode(Direction direction, Message message) {
        int id = registry.idOf(direction, message);
        ByteWriter out = new ByteWriter(128);
        out.writeByte(FrameKind.MESSAGE.tag());
        out.writeVarInt(id);
        message.write(out);
        return out.toByteArray();
    }

    public byte[] encodeServerbound(ServerboundMessage message) {
        byte[] frame = encode(Direction.SERVERBOUND, message);
        if (frame.length > limits.maxServerboundFrameBytes()) {
            throw new IllegalArgumentException(message.getClass().getSimpleName() + " frame of " + frame.length
                    + " bytes exceeds serverbound cap " + limits.maxServerboundFrameBytes());
        }
        return frame;
    }

    public Message decode(Direction direction, byte[] frame, int maxBytes) throws MalformedMessageException {
        if (frame == null) {
            throw new MalformedMessageException("Null frame");
        }
        if (frame.length > maxBytes) {
            throw new MalformedMessageException("Frame of " + frame.length + " bytes exceeds " + maxBytes);
        }
        if (FrameKind.of(frame) != FrameKind.MESSAGE) {
            throw new MalformedMessageException("Expected a message frame");
        }
        ByteReader in = new ByteReader(frame, 1, frame.length - 1);
        int id = in.readVarInt();
        MessageType<?> type = registry.byId(direction, id)
                .orElseThrow(() -> new MalformedMessageException("Unknown " + direction + " message id " + id));
        Message message;
        try {
            message = type.decode(in);
        } catch (RuntimeException e) {
            throw new MalformedMessageException("Invalid " + type.type().getSimpleName() + ": " + e.getMessage(), e);
        }
        in.expectEnd();
        return message;
    }

    public ServerboundMessage decodeServerbound(byte[] frame) throws MalformedMessageException {
        return (ServerboundMessage) decode(Direction.SERVERBOUND, frame, limits.maxServerboundFrameBytes());
    }
}
