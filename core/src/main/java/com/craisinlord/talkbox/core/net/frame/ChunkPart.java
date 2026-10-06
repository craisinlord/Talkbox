package com.craisinlord.talkbox.core.net.frame;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Arrays;
import java.util.Objects;

public final class ChunkPart {
    public static final int MAX_HEADER_BYTES = 21;

    private final int transferId;
    private final int index;
    private final int count;
    private final int totalLength;
    private final byte[] data;

    public ChunkPart(int transferId, int index, int count, int totalLength, byte[] data) {
        if (transferId < 0) {
            throw new IllegalArgumentException("Negative transferId " + transferId);
        }
        if (count < 1 || index < 0 || index >= count) {
            throw new IllegalArgumentException("Invalid part " + index + " of " + count);
        }
        if (totalLength < 0) {
            throw new IllegalArgumentException("Negative totalLength " + totalLength);
        }
        Objects.requireNonNull(data, "data");
        if (data.length == 0 || data.length > totalLength) {
            throw new IllegalArgumentException("Part size " + data.length + " invalid for total " + totalLength);
        }
        this.transferId = transferId;
        this.index = index;
        this.count = count;
        this.totalLength = totalLength;
        this.data = data.clone();
    }

    public int transferId() {
        return transferId;
    }

    public int index() {
        return index;
    }

    public int count() {
        return count;
    }

    public int totalLength() {
        return totalLength;
    }

    public int size() {
        return data.length;
    }

    public byte[] data() {
        return data.clone();
    }

    void copyInto(byte[] target, int offset) {
        System.arraycopy(data, 0, target, offset, data.length);
    }

    public byte[] toFrame() {
        ByteWriter out = new ByteWriter(MAX_HEADER_BYTES + data.length);
        out.writeByte(FrameKind.CHUNK.tag());
        out.writeVarInt(transferId);
        out.writeVarInt(index);
        out.writeVarInt(count);
        out.writeVarInt(totalLength);
        out.writeRaw(data, 0, data.length);
        return out.toByteArray();
    }

    public static ChunkPart parse(byte[] frame) throws MalformedMessageException {
        if (FrameKind.of(frame) != FrameKind.CHUNK) {
            throw new MalformedMessageException("Expected a chunk frame");
        }
        ByteReader in = new ByteReader(frame, 1, frame.length - 1);
        int transferId = in.readUnsignedVarInt(Integer.MAX_VALUE);
        int index = in.readUnsignedVarInt(Integer.MAX_VALUE);
        int count = in.readUnsignedVarInt(Integer.MAX_VALUE);
        int totalLength = in.readUnsignedVarInt(Integer.MAX_VALUE);
        if (count < 1 || index >= count) {
            throw new MalformedMessageException("Invalid part " + index + " of " + count);
        }
        byte[] data = in.readRemaining();
        if (data.length == 0 || data.length > totalLength) {
            throw new MalformedMessageException("Part size " + data.length + " invalid for total " + totalLength);
        }
        return new ChunkPart(transferId, index, count, totalLength, data);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof ChunkPart part
                && transferId == part.transferId
                && index == part.index
                && count == part.count
                && totalLength == part.totalLength
                && Arrays.equals(data, part.data);
    }

    @Override
    public int hashCode() {
        return Objects.hash(transferId, index, count, totalLength, Arrays.hashCode(data));
    }

    @Override
    public String toString() {
        return "ChunkPart[transfer=" + transferId + ", part=" + index + "/" + count + ", size=" + data.length
                + ", total=" + totalLength + "]";
    }
}
