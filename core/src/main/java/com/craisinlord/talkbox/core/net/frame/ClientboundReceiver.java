package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.Direction;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

public final class ClientboundReceiver {
    private final FrameCodec codec;
    private final Reassembler reassembler;

    public ClientboundReceiver(FrameCodec codec, LongSupplier clockMillis) {
        this.codec = Objects.requireNonNull(codec, "codec");
        this.reassembler = new Reassembler(codec.limits(), clockMillis);
    }

    public Optional<ClientboundMessage> receive(byte[] frame) throws MalformedMessageException {
        FrameLimits limits = codec.limits();
        if (frame != null && frame.length > limits.maxClientboundFrameBytes()) {
            throw new MalformedMessageException("Frame of " + frame.length + " bytes exceeds "
                    + limits.maxClientboundFrameBytes());
        }
        if (FrameKind.of(frame) == FrameKind.MESSAGE) {
            return Optional.of(decode(frame, limits.maxClientboundFrameBytes()));
        }
        Optional<byte[]> assembled = reassembler.accept(ChunkPart.parse(frame));
        if (assembled.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(decode(assembled.get(), limits.maxAssembledBytes()));
    }

    public int pendingTransfers() {
        return reassembler.pendingTransfers();
    }

    public int expireStale() {
        return reassembler.expireStale();
    }

    public void reset() {
        reassembler.clear();
    }

    private ClientboundMessage decode(byte[] frame, int maxBytes) throws MalformedMessageException {
        return (ClientboundMessage) codec.decode(Direction.CLIENTBOUND, frame, maxBytes);
    }
}
