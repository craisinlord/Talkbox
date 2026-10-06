package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.wand.WandTarget;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;

public record OpenNpcPicker(WandTarget target, String label, TbId current, List<Entry> entries, int total) implements ClientboundMessage {
    public static final int MAX_ENTRIES = 1_000;
    public static final int MAX_LABEL_CHARS = 128;
    public static final int MAX_NAME_CHARS = 64;
    public static final int MAX_TOTAL = 1_000_000;

    public record Entry(TbId id, String name, String nameKey) {
        public Entry {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
            if (name.length() > MAX_NAME_CHARS) {
                throw new IllegalArgumentException("name longer than " + MAX_NAME_CHARS + " chars");
            }
            nameKey = Localized.clipKey(nameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }

        public Entry(TbId id, String name) {
            this(id, name, null);
        }

        Entry localized(BinaryOperator<String> translator) {
            return nameKey == null ? this : new Entry(id, Localized.clip(Localized.resolve(translator, nameKey, name), MAX_NAME_CHARS));
        }
    }

    public OpenNpcPicker {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(label, "label");
        entries = List.copyOf(entries);
        if (label.length() > MAX_LABEL_CHARS) {
            throw new IllegalArgumentException("label longer than " + MAX_LABEL_CHARS + " chars");
        }
        if (entries.size() > MAX_ENTRIES || total < entries.size() || total > MAX_TOTAL) {
            throw new IllegalArgumentException(entries.size() + " entries of " + total);
        }
    }

    public OpenNpcPicker localized(BinaryOperator<String> translator) {
        return new OpenNpcPicker(target, label, current, entries.stream().map(entry -> entry.localized(translator)).toList(), total);
    }

    public static OpenNpcPicker read(ByteReader in) throws MalformedMessageException {
        try {
            return new OpenNpcPicker(WandTarget.read(in), in.readString(MAX_LABEL_CHARS), in.readNullableId(),
                    in.readList(MAX_ENTRIES, OpenNpcPicker::readEntry), in.readUnsignedVarInt(MAX_TOTAL));
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    private static Entry readEntry(ByteReader in) throws MalformedMessageException {
        return new Entry(in.readId(), in.readString(MAX_NAME_CHARS), in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        target.write(out);
        out.writeString(label, MAX_LABEL_CHARS);
        out.writeNullableId(current);
        out.writeList(entries, MAX_ENTRIES, (o, entry) -> o.writeId(entry.id()).writeString(entry.name(), MAX_NAME_CHARS)
                .writeNullableString(entry.nameKey(), NetLimits.MAX_TRANSLATE_KEY_CHARS));
        out.writeUnsignedVarInt(total, MAX_TOTAL);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onOpenNpcPicker(this);
    }
}
