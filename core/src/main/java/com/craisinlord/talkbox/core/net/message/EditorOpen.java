package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import java.util.UUID;

public record EditorOpen() implements ServerboundMessage {
    public static EditorOpen read(ByteReader in) {
        return new EditorOpen();
    }

    @Override
    public void write(ByteWriter out) {}

    @Override
    public MessageCategory category() {
        return MessageCategory.EDITOR;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onEditorOpen(sender, this);
    }
}
