package com.craisinlord.talkbox.core.net.wire;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetEncoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;

public final class ByteWriter {
    private static final int MAX_CAPACITY = Integer.MAX_VALUE - 8;

    private byte[] buffer;
    private int size;

    public ByteWriter() {
        this(64);
    }

    public ByteWriter(int initialCapacity) {
        if (initialCapacity < 0) {
            throw new IllegalArgumentException("Negative capacity " + initialCapacity);
        }
        this.buffer = new byte[Math.max(16, initialCapacity)];
    }

    public int size() {
        return size;
    }

    public byte[] toByteArray() {
        return Arrays.copyOf(buffer, size);
    }

    public ByteWriter writeByte(int value) {
        ensure(1);
        buffer[size++] = (byte) value;
        return this;
    }

    public ByteWriter writeBoolean(boolean value) {
        return writeByte(value ? 1 : 0);
    }

    public ByteWriter writeInt(int value) {
        ensure(4);
        buffer[size++] = (byte) (value >>> 24);
        buffer[size++] = (byte) (value >>> 16);
        buffer[size++] = (byte) (value >>> 8);
        buffer[size++] = (byte) value;
        return this;
    }

    public ByteWriter writeLong(long value) {
        writeInt((int) (value >>> 32));
        return writeInt((int) value);
    }

    public ByteWriter writeFloat(float value) {
        return writeInt(Float.floatToIntBits(value));
    }

    public ByteWriter writeDouble(double value) {
        return writeLong(Double.doubleToLongBits(value));
    }

    public ByteWriter writeVarInt(int value) {
        int remaining = value;
        while ((remaining & ~0x7F) != 0) {
            writeByte((remaining & 0x7F) | 0x80);
            remaining >>>= 7;
        }
        return writeByte(remaining);
    }

    public ByteWriter writeVarLong(long value) {
        long remaining = value;
        while ((remaining & ~0x7FL) != 0) {
            writeByte((int) (remaining & 0x7F) | 0x80);
            remaining >>>= 7;
        }
        return writeByte((int) remaining);
    }

    public ByteWriter writeSignedVarInt(int value) {
        return writeVarInt((value << 1) ^ (value >> 31));
    }

    public ByteWriter writeSignedVarLong(long value) {
        return writeVarLong((value << 1) ^ (value >> 63));
    }

    public ByteWriter writeUnsignedVarInt(int value, int max) {
        if (value < 0 || value > max) {
            throw new IllegalArgumentException("Value " + value + " outside 0.." + max);
        }
        return writeVarInt(value);
    }

    public ByteWriter writeRaw(byte[] bytes, int offset, int length) {
        Objects.checkFromIndexSize(offset, length, bytes.length);
        ensure(length);
        System.arraycopy(bytes, offset, buffer, size, length);
        size += length;
        return this;
    }

    public ByteWriter writeString(String value, int maxChars) {
        return writeString(value, maxChars, NetLimits.maxUtf8Bytes(maxChars));
    }

    public ByteWriter writeString(String value, int maxChars, int maxBytes) {
        Objects.requireNonNull(value, "value");
        if (value.length() > maxChars) {
            throw new IllegalArgumentException("String of " + value.length() + " chars exceeds " + maxChars);
        }
        byte[] encoded = encodeUtf8(value);
        if (encoded.length > maxBytes) {
            throw new IllegalArgumentException("String of " + encoded.length + " bytes exceeds " + maxBytes);
        }
        writeVarInt(encoded.length);
        return writeRaw(encoded, 0, encoded.length);
    }

    public ByteWriter writeId(TbId id) {
        Objects.requireNonNull(id, "id");
        return writeString(id.toString(), NetLimits.MAX_ID_CHARS);
    }

    public ByteWriter writeUuid(UUID uuid) {
        Objects.requireNonNull(uuid, "uuid");
        writeLong(uuid.getMostSignificantBits());
        return writeLong(uuid.getLeastSignificantBits());
    }

    public <E extends Enum<E>> ByteWriter writeEnum(E value) {
        Objects.requireNonNull(value, "value");
        return writeVarInt(value.ordinal());
    }

    public <T> ByteWriter writeNullable(T value, WireEncoder<? super T> encoder) {
        writeBoolean(value != null);
        if (value != null) {
            encoder.encode(this, value);
        }
        return this;
    }

    public ByteWriter writeNullableString(String value, int maxChars) {
        return writeNullable(value, (out, v) -> out.writeString(v, maxChars));
    }

    public ByteWriter writeNullableId(TbId value) {
        return writeNullable(value, ByteWriter::writeId);
    }

    public <T> ByteWriter writeList(Collection<? extends T> values, int maxSize, WireEncoder<? super T> encoder) {
        Objects.requireNonNull(values, "values");
        writeLength(values.size(), maxSize, "list");
        for (T value : values) {
            encoder.encode(this, value);
        }
        return this;
    }

    private void writeLength(int length, int max, String what) {
        if (length > max) {
            throw new IllegalArgumentException(what + " of size " + length + " exceeds " + max);
        }
        writeVarInt(length);
    }

    private static byte[] encodeUtf8(String value) {
        CharsetEncoder encoder = StandardCharsets.UTF_8.newEncoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            ByteBuffer encoded = encoder.encode(CharBuffer.wrap(value));
            byte[] bytes = new byte[encoded.remaining()];
            encoded.get(bytes);
            return bytes;
        } catch (CharacterCodingException e) {
            throw new IllegalArgumentException("String is not valid UTF-16", e);
        }
    }

    private void ensure(int extra) {
        int required = size + extra;
        if (required < 0 || required > MAX_CAPACITY) {
            throw new IllegalStateException("ByteWriter capacity exceeded");
        }
        if (required > buffer.length) {
            int grown = (int) Math.min(MAX_CAPACITY, Math.max(required, (long) buffer.length * 2));
            buffer = Arrays.copyOf(buffer, grown);
        }
    }
}
