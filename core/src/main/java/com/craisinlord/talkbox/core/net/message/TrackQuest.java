package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record TrackQuest(TbId questId, boolean tracked) implements ServerboundMessage {
    public TrackQuest {
        Objects.requireNonNull(questId, "questId");
    }

    public static TrackQuest read(ByteReader in) throws MalformedMessageException {
        return new TrackQuest(in.readId(), in.readBoolean());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeId(questId);
        out.writeBoolean(tracked);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.QUEST;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onTrackQuest(sender, this);
    }
}
