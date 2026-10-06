package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.Direction;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import java.util.List;
import java.util.Objects;

public final class ClientboundSender {
    private final FrameCodec codec;
    private final Chunker chunker;

    public ClientboundSender(FrameCodec codec) {
        this.codec = Objects.requireNonNull(codec, "codec");
        this.chunker = new Chunker(codec.limits());
    }

    public List<byte[]> encode(ClientboundMessage message) {
        return chunker.split(codec.encode(Direction.CLIENTBOUND, message));
    }
}
