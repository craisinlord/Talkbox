package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.List;
import java.util.Objects;

public record EditorOpened(int editor, boolean refresh, TbId dialogue, String node, List<Field> fields, boolean canUndo, boolean canRedo)
        implements ClientboundMessage {
    public static final int MAX_FIELDS = 64;
    public static final int MAX_PLACES = 3;
    public static final int MAX_LABEL_CHARS = 256;
    public static final int MAX_NOTE_CHARS = 512;
    public static final int MAX_USES = 1_000_000;

    public enum FieldKind { LINE, PROMPT, CHOICE, HINT }

    public enum PlaceKind { FILE, TEMPLATE, OVERRIDE, PARAMETER }

    public enum Memory { KEPT, ID_WRITTEN, KEPT_HERE, LOST }

    public enum Access { WRITE, COPY, READ_ONLY, LEASED }

    public record Field(FieldKind kind, String key, TbId speaker, String speakerName, String speakerNameKey, String mood, String translateKey,
            String problem, List<PlaceInfo> places) {
        public Field(FieldKind kind, String key, TbId speaker, String mood, String translateKey, String problem, List<PlaceInfo> places) {
            this(kind, key, speaker, "", null, mood, translateKey, problem, places);
        }

        public Field {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(speaker, "speaker");
            key = clip(key, NetLimits.MAX_LINE_REF_CHARS);
            speakerName = clip(speakerName, NetLimits.MAX_NAME_CHARS);
            speakerNameKey = Localized.clipKey(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            mood = clip(mood, NetLimits.MAX_MOOD_CHARS);
            translateKey = clip(translateKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            problem = clip(problem, MAX_NOTE_CHARS);
            places = List.copyOf(places);
            if (places.size() > MAX_PLACES) {
                throw new IllegalArgumentException(places.size() + " places");
            }
        }

        static Field read(ByteReader in) throws MalformedMessageException {
            return new Field(in.readEnum(FieldKind.class), in.readString(NetLimits.MAX_LINE_REF_CHARS), in.readId(),
                    in.readString(NetLimits.MAX_NAME_CHARS), in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                    in.readString(NetLimits.MAX_MOOD_CHARS), in.readString(NetLimits.MAX_TRANSLATE_KEY_CHARS), in.readString(MAX_NOTE_CHARS),
                    in.readList(MAX_PLACES, PlaceInfo::read));
        }

        void write(ByteWriter out) {
            out.writeEnum(kind);
            out.writeString(key, NetLimits.MAX_LINE_REF_CHARS);
            out.writeId(speaker);
            out.writeString(speakerName, NetLimits.MAX_NAME_CHARS);
            out.writeNullableString(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeString(mood, NetLimits.MAX_MOOD_CHARS);
            out.writeString(translateKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeString(problem, MAX_NOTE_CHARS);
            out.writeList(places, MAX_PLACES, (o, place) -> place.write(o));
        }
    }

    public record PlaceInfo(PlaceKind kind, String file, String source, String text, String parameter, int uses, Memory memory, Access access,
            String note) {
        public PlaceInfo {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(memory, "memory");
            Objects.requireNonNull(access, "access");
            file = clip(file, MAX_LABEL_CHARS);
            source = clip(source, MAX_LABEL_CHARS);
            parameter = clip(parameter, MAX_LABEL_CHARS);
            note = clip(note, MAX_NOTE_CHARS);
            uses = Math.max(0, Math.min(MAX_USES, uses));
            if (text.length() > EditorSave.MAX_TEXT_CHARS) {
                throw new IllegalArgumentException("text longer than " + EditorSave.MAX_TEXT_CHARS + " chars");
            }
        }

        static PlaceInfo read(ByteReader in) throws MalformedMessageException {
            return new PlaceInfo(in.readEnum(PlaceKind.class), in.readString(MAX_LABEL_CHARS), in.readString(MAX_LABEL_CHARS),
                    in.readString(EditorSave.MAX_TEXT_CHARS), in.readString(MAX_LABEL_CHARS), in.readUnsignedVarInt(MAX_USES),
                    in.readEnum(Memory.class), in.readEnum(Access.class), in.readString(MAX_NOTE_CHARS));
        }

        void write(ByteWriter out) {
            out.writeEnum(kind);
            out.writeString(file, MAX_LABEL_CHARS);
            out.writeString(source, MAX_LABEL_CHARS);
            out.writeString(text, EditorSave.MAX_TEXT_CHARS);
            out.writeString(parameter, MAX_LABEL_CHARS);
            out.writeUnsignedVarInt(uses, MAX_USES);
            out.writeEnum(memory);
            out.writeEnum(access);
            out.writeString(note, MAX_NOTE_CHARS);
        }
    }

    public EditorOpened {
        Objects.requireNonNull(dialogue, "dialogue");
        node = clip(node, NetLimits.MAX_LINE_REF_CHARS);
        fields = List.copyOf(fields);
        if (fields.size() > MAX_FIELDS || editor < 0) {
            throw new IllegalArgumentException(fields.size() + " fields");
        }
    }

    public static EditorOpened read(ByteReader in) throws MalformedMessageException {
        return new EditorOpened(in.readUnsignedVarInt(Integer.MAX_VALUE), in.readBoolean(), in.readId(), in.readString(NetLimits.MAX_LINE_REF_CHARS),
                in.readList(MAX_FIELDS, Field::read), in.readBoolean(), in.readBoolean());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUnsignedVarInt(editor, Integer.MAX_VALUE);
        out.writeBoolean(refresh);
        out.writeId(dialogue);
        out.writeString(node, NetLimits.MAX_LINE_REF_CHARS);
        out.writeList(fields, MAX_FIELDS, (o, field) -> field.write(o));
        out.writeBoolean(canUndo);
        out.writeBoolean(canRedo);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onEditorOpened(this);
    }

    static String clip(String text, int max) {
        if (text == null) {
            return "";
        }
        if (text.length() <= max) {
            return text;
        }
        int end = Character.isHighSurrogate(text.charAt(max - 1)) ? max - 1 : max;
        return text.substring(0, end);
    }
}
