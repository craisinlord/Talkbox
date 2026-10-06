package com.craisinlord.talkbox.core.net.wire;

import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;

public final class TextValues {
    private TextValues() {}

    public static List<TextValue> checked(List<TextValue> values) {
        List<TextValue> copy = values == null ? List.of() : List.copyOf(values);
        if (copy.size() > TextValue.MAX_VALUES) {
            throw new IllegalArgumentException(copy.size() + " text values, at most " + TextValue.MAX_VALUES);
        }
        return copy;
    }

    public static List<TextValue> read(ByteReader in) throws MalformedMessageException {
        return in.readList(TextValue.MAX_VALUES, TextValues::readValue);
    }

    public static void write(ByteWriter out, List<TextValue> values) {
        out.writeList(values, TextValue.MAX_VALUES, TextValues::writeValue);
    }

    private static TextValue readValue(ByteReader in) throws MalformedMessageException {
        String tag = in.readString(TextValue.MAX_TAG_CHARS);
        if (tag.isEmpty()) {
            throw new MalformedMessageException("Empty value tag");
        }
        return new TextValue(tag, in.readString(TextValue.MAX_TEXT_CHARS), in.readNullableString(TextValue.MAX_KEY_CHARS));
    }

    private static void writeValue(ByteWriter out, TextValue value) {
        out.writeString(value.tag(), TextValue.MAX_TAG_CHARS);
        out.writeString(value.text(), TextValue.MAX_TEXT_CHARS);
        out.writeNullableString(value.key(), TextValue.MAX_KEY_CHARS);
    }
}
