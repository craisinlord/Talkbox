package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;
import java.util.UUID;

public record EditorSave(int editor, int request, int field, int place, Mode mode, String text) implements ServerboundMessage {
    public static final int MAX_TEXT_CHARS = 8_192;

    public enum Mode { CHECK, SAVE, SAVE_ANYWAY }

    public EditorSave {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(text, "text");
        if (text.length() > MAX_TEXT_CHARS) {
            throw new IllegalArgumentException("text longer than " + MAX_TEXT_CHARS + " chars");
        }
        if (text.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) {
            throw new IllegalArgumentException("text has a control character");
        }
        if (field < 0 || field >= EditorOpened.MAX_FIELDS || place < 0 || place >= EditorOpened.MAX_PLACES || editor < 0 || request < 0) {
            throw new IllegalArgumentException("field " + field + ", place " + place);
        }
    }

    public boolean writes() {
        return mode != Mode.CHECK;
    }

    public static EditorSave read(ByteReader in) throws MalformedMessageException {
        try {
            return new EditorSave(in.readUnsignedVarInt(Integer.MAX_VALUE), in.readUnsignedVarInt(Integer.MAX_VALUE),
                    in.readUnsignedVarInt(EditorOpened.MAX_FIELDS - 1), in.readUnsignedVarInt(EditorOpened.MAX_PLACES - 1), in.readEnum(Mode.class),
                    in.readString(MAX_TEXT_CHARS));
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUnsignedVarInt(editor, Integer.MAX_VALUE);
        out.writeUnsignedVarInt(request, Integer.MAX_VALUE);
        out.writeUnsignedVarInt(field, EditorOpened.MAX_FIELDS - 1);
        out.writeUnsignedVarInt(place, EditorOpened.MAX_PLACES - 1);
        out.writeEnum(mode);
        out.writeString(text, MAX_TEXT_CHARS);
    }

    @Override
    public MessageCategory category() {
        return MessageCategory.EDITOR;
    }

    @Override
    public void dispatch(UUID sender, ServerboundHandler handler) {
        handler.onEditorSave(sender, this);
    }
}
