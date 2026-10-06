package com.craisinlord.talkbox.core.net.wire;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class ByteReader {
    private final byte[] data;
    private final int end;
    private int position;

    public ByteReader(byte[] data) {
        this(data, 0, Objects.requireNonNull(data, "data").length);
    }

    public ByteReader(byte[] data, int offset, int length) {
        Objects.requireNonNull(data, "data");
        Objects.checkFromIndexSize(offset, length, data.length);
        this.data = data;
        this.position = offset;
        this.end = offset + length;
    }

    public int remaining() {
        return end - position;
    }

    public boolean hasRemaining() {
        return position < end;
    }

    public void expectEnd() throws MalformedMessageException {
        if (position != end) {
            throw new MalformedMessageException(remaining() + " trailing bytes");
        }
    }

    public byte readByte() throws MalformedMessageException {
        require(1);
        return data[position++];
    }

    public int readUnsignedByte() throws MalformedMessageException {
        return readByte() & 0xFF;
    }

    public boolean readBoolean() throws MalformedMessageException {
        int value = readUnsignedByte();
        if (value > 1) {
            throw new MalformedMessageException("Invalid boolean byte " + value);
        }
        return value == 1;
    }

    public int readInt() throws MalformedMessageException {
        require(4);
        int value = 0;
        for (int i = 0; i < 4; i++) {
            value = (value << 8) | (data[position++] & 0xFF);
        }
        return value;
    }

    public long readLong() throws MalformedMessageException {
        long high = readInt() & 0xFFFFFFFFL;
        long low = readInt() & 0xFFFFFFFFL;
        return (high << 32) | low;
    }

    public float readFloat() throws MalformedMessageException {
        return Float.intBitsToFloat(readInt());
    }

    public float readFiniteFloat() throws MalformedMessageException {
        float value = readFloat();
        if (!Float.isFinite(value)) {
            throw new MalformedMessageException("Non-finite float " + value);
        }
        return value;
    }

    public double readDouble() throws MalformedMessageException {
        return Double.longBitsToDouble(readLong());
    }

    public double readFiniteDouble() throws MalformedMessageException {
        double value = readDouble();
        if (!Double.isFinite(value)) {
            throw new MalformedMessageException("Non-finite double " + value);
        }
        return value;
    }

    public int readVarInt() throws MalformedMessageException {
        int result = 0;
        for (int index = 0; index < 5; index++) {
            int current = readUnsignedByte();
            if (index == 4 && (current & 0xF0) != 0) {
                throw new MalformedMessageException("VarInt overflows 32 bits");
            }
            result |= (current & 0x7F) << (7 * index);
            if ((current & 0x80) == 0) {
                return result;
            }
        }
        throw new MalformedMessageException("VarInt longer than 5 bytes");
    }

    public long readVarLong() throws MalformedMessageException {
        long result = 0;
        for (int index = 0; index < 10; index++) {
            int current = readUnsignedByte();
            if (index == 9 && (current & 0xFE) != 0) {
                throw new MalformedMessageException("VarLong overflows 64 bits");
            }
            result |= (long) (current & 0x7F) << (7 * index);
            if ((current & 0x80) == 0) {
                return result;
            }
        }
        throw new MalformedMessageException("VarLong longer than 10 bytes");
    }

    public int readSignedVarInt() throws MalformedMessageException {
        int raw = readVarInt();
        return (raw >>> 1) ^ -(raw & 1);
    }

    public long readSignedVarLong() throws MalformedMessageException {
        long raw = readVarLong();
        return (raw >>> 1) ^ -(raw & 1L);
    }

    public int readUnsignedVarInt(int max) throws MalformedMessageException {
        int value = readVarInt();
        if (value < 0 || value > max) {
            throw new MalformedMessageException("Value " + value + " outside 0.." + max);
        }
        return value;
    }

    public byte[] readRemaining() {
        byte[] bytes = new byte[remaining()];
        System.arraycopy(data, position, bytes, 0, bytes.length);
        position = end;
        return bytes;
    }

    public String readString(int maxChars) throws MalformedMessageException {
        return readString(maxChars, NetLimits.maxUtf8Bytes(maxChars));
    }

    public String readString(int maxChars, int maxBytes) throws MalformedMessageException {
        int length = readLength(maxBytes, "string");
        require(length);
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        String value;
        try {
            value = decoder.decode(ByteBuffer.wrap(data, position, length)).toString();
        } catch (CharacterCodingException e) {
            throw new MalformedMessageException("Invalid UTF-8 string", e);
        }
        position += length;
        if (value.length() > maxChars) {
            throw new MalformedMessageException("String of " + value.length() + " chars exceeds " + maxChars);
        }
        return value;
    }

    public TbId readId() throws MalformedMessageException {
        String raw = readString(NetLimits.MAX_ID_CHARS);
        if (raw.indexOf(':') < 0) {
            throw new MalformedMessageException("Id without namespace '" + raw + "'");
        }
        TbId id = TbId.tryParse(raw, TbId.DEFAULT_NAMESPACE);
        if (id == null) {
            throw new MalformedMessageException("Invalid id '" + raw + "'");
        }
        return id;
    }

    public UUID readUuid() throws MalformedMessageException {
        long most = readLong();
        long least = readLong();
        return new UUID(most, least);
    }

    public <E extends Enum<E>> E readEnum(Class<E> type) throws MalformedMessageException {
        E[] constants = type.getEnumConstants();
        int ordinal = readVarInt();
        if (ordinal < 0 || ordinal >= constants.length) {
            throw new MalformedMessageException("Invalid " + type.getSimpleName() + " ordinal " + ordinal);
        }
        return constants[ordinal];
    }

    public <T> T readNullable(WireDecoder<? extends T> decoder) throws MalformedMessageException {
        return readBoolean() ? decoder.decode(this) : null;
    }

    public String readNullableString(int maxChars) throws MalformedMessageException {
        return readNullable(in -> in.readString(maxChars));
    }

    public TbId readNullableId() throws MalformedMessageException {
        return readNullable(ByteReader::readId);
    }

    public <T> List<T> readList(int maxSize, WireDecoder<? extends T> decoder) throws MalformedMessageException {
        int size = readLength(maxSize, "list");
        List<T> values = new ArrayList<>(Math.min(size, remaining()));
        for (int i = 0; i < size; i++) {
            values.add(decoder.decode(this));
        }
        return Collections.unmodifiableList(values);
    }

    private int readLength(int max, String what) throws MalformedMessageException {
        int length = readVarInt();
        if (length < 0) {
            throw new MalformedMessageException("Negative " + what + " length " + length);
        }
        if (length > max) {
            throw new MalformedMessageException(what + " length " + length + " exceeds " + max);
        }
        return length;
    }

    private void require(int count) throws MalformedMessageException {
        if (count < 0 || count > remaining()) {
            throw new MalformedMessageException("Truncated: need " + count + " bytes, have " + remaining());
        }
    }
}
