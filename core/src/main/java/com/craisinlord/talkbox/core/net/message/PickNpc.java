package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.util.Objects;
import java.util.UUID;

public record PickNpc(WandTarget target, TbId npc) implements ServerboundMessage {
    public PickNpc {
        Objects.requireNonNull(target, "target");
    }

    public static PickNpc read(ByteReader in) throws MalformedMessageException {
        return new PickNpc(WandTarget.read(in), in.readNullableId());
    }

    @Override
    public void write(ByteWriter out) {
        target.write(out);
        out.writeNullableId(npc);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.QUEST;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onPickNpc(sender, this);
    }
}
