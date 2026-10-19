package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public record WireAnchor(Kind kind, int entityId, Vec3 offset) {
    public enum Kind { WORLD, PLAYER, ENTITY }

    public WireAnchor {
        Objects.requireNonNull(kind, "kind");
        offset = offset == null ? Vec3.ZERO : offset;
        entityId = kind == Kind.ENTITY ? entityId : -1;
    }

    public static WireAnchor world(Vec3 position) {
        return new WireAnchor(Kind.WORLD, -1, position);
    }

    public static WireAnchor player(Vec3 offset) {
        return new WireAnchor(Kind.PLAYER, -1, offset);
    }

    public static WireAnchor entity(int entityId, Vec3 offset) {
        return new WireAnchor(Kind.ENTITY, entityId, offset);
    }

    public static WireAnchor read(ByteReader in) throws MalformedMessageException {
        Kind kind = in.readEnum(Kind.class);
        int entity = kind == Kind.ENTITY ? in.readVarInt() : -1;
        Vec3 offset = new Vec3(SequencePayload.readCoordinate(in), SequencePayload.readCoordinate(in), SequencePayload.readCoordinate(in));
        return new WireAnchor(kind, entity, offset);
    }

    public void write(ByteWriter out) {
        out.writeEnum(kind);
        if (kind == Kind.ENTITY) {
            out.writeVarInt(entityId);
        }
        out.writeDouble(offset.x());
        out.writeDouble(offset.y());
        out.writeDouble(offset.z());
    }
}
