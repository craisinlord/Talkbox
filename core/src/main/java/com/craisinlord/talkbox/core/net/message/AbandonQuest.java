package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record AbandonQuest(TbId questId) implements ServerboundMessage {
    public AbandonQuest {
        Objects.requireNonNull(questId, "questId");
    }

    public static AbandonQuest read(ByteReader in) throws MalformedMessageException {
        return new AbandonQuest(in.readId());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeId(questId);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.QUEST;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onAbandonQuest(sender, this);
    }
}
