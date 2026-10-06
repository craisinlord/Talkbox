package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record QuestRemoved(TbId questId) implements ClientboundMessage {
    public QuestRemoved {
        Objects.requireNonNull(questId, "questId");
    }

    public static QuestRemoved read(ByteReader in) throws MalformedMessageException {
        return new QuestRemoved(in.readId());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeId(questId);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onQuestRemoved(this);
    }
}
