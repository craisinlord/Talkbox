package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import java.util.Objects;

public record RelationshipSyncMessage(RelationshipSync payload) implements ClientboundMessage {
    public RelationshipSyncMessage {
        Objects.requireNonNull(payload, "payload");
    }

    public static RelationshipSyncMessage read(ByteReader in) throws MalformedMessageException {
        try {
            return new RelationshipSyncMessage(RelationshipSync.read(in));
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    @Override
    public void write(ByteWriter out) {
        payload.write(out);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onRelationshipSync(this);
    }
}
