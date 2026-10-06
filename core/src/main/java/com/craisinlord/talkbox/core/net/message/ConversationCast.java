package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ConversationCast(UUID sessionId, List<Member> members) implements ClientboundMessage, SessionScoped {
    public ConversationCast {
        Objects.requireNonNull(sessionId, "sessionId");
        members = List.copyOf(members);
    }

    public record Member(TbId speaker, Integer entity, String name, String nameKey) {
        public Member {
            Objects.requireNonNull(speaker, "speaker");
        }

        public Member(TbId speaker, Integer entity, String name) {
            this(speaker, entity, name, null);
        }

        static Member read(ByteReader in) throws MalformedMessageException {
            return new Member(in.readId(), in.readNullable(ByteReader::readSignedVarInt), in.readNullableString(NetLimits.MAX_NAME_CHARS),
                    in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS));
        }

        static void write(ByteWriter out, Member member) {
            out.writeId(member.speaker());
            out.writeNullable(member.entity(), ByteWriter::writeSignedVarInt);
            out.writeNullableString(member.name(), NetLimits.MAX_NAME_CHARS);
            out.writeNullableString(member.nameKey(), NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
    }

    public static ConversationCast read(ByteReader in) throws MalformedMessageException {
        return new ConversationCast(in.readUuid(), in.readList(NetLimits.MAX_SPEAKERS, Member::read));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeList(members, NetLimits.MAX_SPEAKERS, Member::write);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onConversationCast(this);
    }
}
