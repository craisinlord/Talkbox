package com.craisinlord.talkbox.core.net.frame;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

public final class Chunker {
    private final int maxFrameBytes;
    private final int maxAssembledBytes;
    private final int maxParts;
    private final AtomicInteger nextTransferId = new AtomicInteger();

    public Chunker(FrameLimits limits) {
        this(limits.maxClientboundFrameBytes(), limits.maxAssembledBytes(), limits.maxChunkParts());
    }

    public Chunker(int maxFrameBytes, int maxAssembledBytes, int maxParts) {
        if (maxFrameBytes <= ChunkPart.MAX_HEADER_BYTES) {
            throw new IllegalArgumentException("maxFrameBytes " + maxFrameBytes + " too small");
        }
        this.maxFrameBytes = maxFrameBytes;
        this.maxAssembledBytes = maxAssembledBytes;
        this.maxParts = maxParts;
    }

    public int maxFrameBytes() {
        return maxFrameBytes;
    }

    public List<byte[]> split(byte[] messageFrame) {
        Objects.requireNonNull(messageFrame, "messageFrame");
        if (messageFrame.length <= maxFrameBytes) {
            return List.of(messageFrame);
        }
        if (messageFrame.length > maxAssembledBytes) {
            throw new IllegalArgumentException("Frame of " + messageFrame.length + " bytes exceeds assembled cap "
                    + maxAssembledBytes);
        }
        int partSize = maxFrameBytes - ChunkPart.MAX_HEADER_BYTES;
        int count = (messageFrame.length + partSize - 1) / partSize;
        if (count > maxParts) {
            throw new IllegalArgumentException("Frame needs " + count + " parts, cap is " + maxParts);
        }
        int transferId = nextTransferId.getAndUpdate(id -> id == Integer.MAX_VALUE ? 0 : id + 1);
        List<byte[]> frames = new ArrayList<>(count);
        for (int index = 0; index < count; index++) {
            int from = index * partSize;
            int to = Math.min(messageFrame.length, from + partSize);
            byte[] data = Arrays.copyOfRange(messageFrame, from, to);
            frames.add(new ChunkPart(transferId, index, count, messageFrame.length, data).toFrame());
        }
        return List.copyOf(frames);
    }
}
