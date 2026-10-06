package com.craisinlord.talkbox.core.net.wire;

@FunctionalInterface
public interface WireEncoder<T> {
    void encode(ByteWriter out, T value);
}
