package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.LongSupplier;

public final class Reassembler {
    private final int maxAssembledBytes;
    private final int maxParts;
    private final int maxConcurrentTransfers;
    private final long timeoutMillis;
    private final LongSupplier clockMillis;
    private final Map<Integer, Transfer> transfers = new LinkedHashMap<>();

    public Reassembler(FrameLimits limits, LongSupplier clockMillis) {
        this.maxAssembledBytes = limits.maxAssembledBytes();
        this.maxParts = limits.maxChunkParts();
        this.maxConcurrentTransfers = limits.maxConcurrentTransfers();
        this.timeoutMillis = limits.transferTimeoutMillis();
        this.clockMillis = Objects.requireNonNull(clockMillis, "clockMillis");
    }

    public synchronized Optional<byte[]> accept(ChunkPart part) throws MalformedMessageException {
        Objects.requireNonNull(part, "part");
        long now = clockMillis.getAsLong();
        expire(now);
        if (part.count() > maxParts) {
            throw new MalformedMessageException("Transfer of " + part.count() + " parts exceeds " + maxParts);
        }
        if (part.totalLength() > maxAssembledBytes) {
            throw new MalformedMessageException("Transfer of " + part.totalLength() + " bytes exceeds "
                    + maxAssembledBytes);
        }
        Transfer transfer = transfers.get(part.transferId());
        if (transfer == null) {
            if (transfers.size() >= maxConcurrentTransfers) {
                throw new MalformedMessageException("Too many concurrent transfers");
            }
            transfer = new Transfer(part.count(), part.totalLength(), now);
            transfers.put(part.transferId(), transfer);
        } else if (transfer.parts.length != part.count() || transfer.totalLength != part.totalLength()) {
            transfers.remove(part.transferId());
            throw new MalformedMessageException("Inconsistent header for transfer " + part.transferId());
        }
        if (transfer.parts[part.index()] != null) {
            transfers.remove(part.transferId());
            throw new MalformedMessageException("Duplicate part " + part.index() + " of transfer "
                    + part.transferId());
        }
        if ((long) transfer.receivedBytes + part.size() > transfer.totalLength) {
            transfers.remove(part.transferId());
            throw new MalformedMessageException("Transfer " + part.transferId() + " exceeds declared length");
        }
        transfer.parts[part.index()] = part;
        transfer.heardMillis = now;
        transfer.receivedBytes += part.size();
        transfer.receivedParts++;
        if (transfer.receivedParts < transfer.parts.length) {
            return Optional.empty();
        }
        transfers.remove(part.transferId());
        if (transfer.receivedBytes != transfer.totalLength) {
            throw new MalformedMessageException("Transfer " + part.transferId() + " is short: "
                    + transfer.receivedBytes + " of " + transfer.totalLength + " bytes");
        }
        byte[] assembled = new byte[transfer.totalLength];
        int offset = 0;
        for (ChunkPart piece : transfer.parts) {
            piece.copyInto(assembled, offset);
            offset += piece.size();
        }
        return Optional.of(assembled);
    }

    public synchronized int expireStale() {
        return expire(clockMillis.getAsLong());
    }

    public synchronized int pendingTransfers() {
        return transfers.size();
    }

    public synchronized void clear() {
        transfers.clear();
    }

    private int expire(long now) {
        int removed = 0;
        Iterator<Transfer> iterator = transfers.values().iterator();
        while (iterator.hasNext()) {
            if (now - iterator.next().heardMillis >= timeoutMillis) {
                iterator.remove();
                removed++;
            }
        }
        return removed;
    }

    private static final class Transfer {
        private final ChunkPart[] parts;
        private final int totalLength;
        private long heardMillis;
        private int receivedParts;
        private int receivedBytes;

        private Transfer(int count, int totalLength, long heardMillis) {
            this.parts = new ChunkPart[count];
            this.totalLength = totalLength;
            this.heardMillis = heardMillis;
        }
    }
}
