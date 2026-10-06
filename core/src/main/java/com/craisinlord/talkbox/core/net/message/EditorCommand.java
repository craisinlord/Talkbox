package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record EditorCommand(int editor, int request, Kind kind) implements ServerboundMessage {
    public enum Kind { CLOSE, UNDO, REDO, TAKE_OVER, REFRESH, PAGE }

    public EditorCommand {
        Objects.requireNonNull(kind, "kind");
        if (editor < 0 || request < 0) {
            throw new IllegalArgumentException("editor " + editor + ", request " + request);
        }
    }

    public static EditorCommand read(ByteReader in) throws MalformedMessageException {
        return new EditorCommand(in.readUnsignedVarInt(Integer.MAX_VALUE), in.readUnsignedVarInt(Integer.MAX_VALUE), in.readEnum(Kind.class));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUnsignedVarInt(editor, Integer.MAX_VALUE);
        out.writeUnsignedVarInt(request, Integer.MAX_VALUE);
        out.writeEnum(kind);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.EDITOR;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onEditorCommand(sender, this);
    }
}
