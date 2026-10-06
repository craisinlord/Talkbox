package com.craisinlord.talkbox.core.net.wire;

@FunctionalInterface
public interface WireDecoder<T> {
    T decode(ByteReader in) throws MalformedMessageException;
}
