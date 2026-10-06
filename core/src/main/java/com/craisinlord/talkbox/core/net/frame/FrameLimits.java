package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.NetLimits;

public record FrameLimits(
        int maxServerboundFrameBytes,
        int maxClientboundFrameBytes,
        int maxAssembledBytes,
        int maxChunkParts,
        int maxConcurrentTransfers,
        long transferTimeoutMillis) {
    public static final int MIN_FRAME_BYTES = 256;
    public static final int VANILLA_SERVERBOUND_LIMIT = 32_767;

    public FrameLimits {
        check(maxServerboundFrameBytes, MIN_FRAME_BYTES, VANILLA_SERVERBOUND_LIMIT, "maxServerboundFrameBytes");
        check(maxClientboundFrameBytes, MIN_FRAME_BYTES, NetLimits.MAX_CLIENTBOUND_FRAME_BYTES,
                "maxClientboundFrameBytes");
        check(maxAssembledBytes, maxClientboundFrameBytes, Integer.MAX_VALUE - 8, "maxAssembledBytes");
        check(maxChunkParts, 1, 65_536, "maxChunkParts");
        check(maxConcurrentTransfers, 1, 1_024, "maxConcurrentTransfers");
        if (transferTimeoutMillis <= 0) {
            throw new IllegalArgumentException("transferTimeoutMillis must be positive");
        }
    }

    public static FrameLimits defaults() {
        return new FrameLimits(
                NetLimits.MAX_SERVERBOUND_FRAME_BYTES,
                NetLimits.DEFAULT_CLIENTBOUND_FRAME_BYTES,
                NetLimits.DEFAULT_MAX_ASSEMBLED_BYTES,
                NetLimits.DEFAULT_MAX_CHUNK_PARTS,
                NetLimits.DEFAULT_MAX_CONCURRENT_TRANSFERS,
                NetLimits.DEFAULT_TRANSFER_TIMEOUT_MILLIS);
    }

    public FrameLimits withClientboundFrameBytes(int bytes) {
        return new FrameLimits(maxServerboundFrameBytes, bytes, Math.max(bytes, maxAssembledBytes), maxChunkParts,
                maxConcurrentTransfers, transferTimeoutMillis);
    }

    public FrameLimits withMaxAssembledBytes(int bytes) {
        return new FrameLimits(maxServerboundFrameBytes, maxClientboundFrameBytes, bytes, maxChunkParts,
                maxConcurrentTransfers, transferTimeoutMillis);
    }

    public FrameLimits withServerboundFrameBytes(int bytes) {
        return new FrameLimits(bytes, maxClientboundFrameBytes, maxAssembledBytes, maxChunkParts,
                maxConcurrentTransfers, transferTimeoutMillis);
    }

    public FrameLimits withMaxChunkParts(int parts) {
        return new FrameLimits(maxServerboundFrameBytes, maxClientboundFrameBytes, maxAssembledBytes, parts,
                maxConcurrentTransfers, transferTimeoutMillis);
    }

    public FrameLimits withMaxConcurrentTransfers(int transfers) {
        return new FrameLimits(maxServerboundFrameBytes, maxClientboundFrameBytes, maxAssembledBytes, maxChunkParts,
                transfers, transferTimeoutMillis);
    }

    public FrameLimits withTransferTimeoutMillis(long millis) {
        return new FrameLimits(maxServerboundFrameBytes, maxClientboundFrameBytes, maxAssembledBytes, maxChunkParts,
                maxConcurrentTransfers, millis);
    }

    private static void check(int value, int min, int max, String name) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " " + value + " outside " + min + ".." + max);
        }
    }
}
