package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.UUID;

public interface SequencePayload {
    UUID runId();

    void write(ByteWriter out);

    static UUID readNullableUuid(ByteReader in) throws MalformedMessageException {
        return in.readBoolean() ? in.readUuid() : null;
    }

    static void writeNullableUuid(ByteWriter out, UUID value) {
        out.writeBoolean(value != null);
        if (value != null) {
            out.writeUuid(value);
        }
    }

    static double readCoordinate(ByteReader in) throws MalformedMessageException {
        double value = in.readFiniteDouble();
        if (Math.abs(value) > SequenceNetLimits.MAX_COORDINATE) {
            throw new MalformedMessageException("Coordinate out of range: " + value);
        }
        return value;
    }

    static float readUnit(ByteReader in) throws MalformedMessageException {
        float value = in.readFiniteFloat();
        if (value < 0f || value > 1f) {
            throw new MalformedMessageException("Expected 0..1 but got " + value);
        }
        return value;
    }

    static float readRange(ByteReader in, float min, float max) throws MalformedMessageException {
        float value = in.readFiniteFloat();
        if (value < min || value > max) {
            throw new MalformedMessageException("Expected " + min + ".." + max + " but got " + value);
        }
        return value;
    }
}
