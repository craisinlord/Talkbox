package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record ShowToast(String titleKeyOrText, String subtitleKeyOrText, TbId icon) implements ClientboundMessage {
    public static final int MAX_TEXT_CHARS = 256;

    public ShowToast {
        Objects.requireNonNull(titleKeyOrText, "titleKeyOrText");
        checkLength(titleKeyOrText, "title");
        if (subtitleKeyOrText != null) {
            checkLength(subtitleKeyOrText, "subtitle");
        }
    }

    private static void checkLength(String text, String name) {
        if (text.length() > MAX_TEXT_CHARS) {
            throw new IllegalArgumentException(name + " longer than " + MAX_TEXT_CHARS + " chars");
        }
    }

    public static ShowToast read(ByteReader in) throws MalformedMessageException {
        return new ShowToast(in.readString(MAX_TEXT_CHARS), in.readNullableString(MAX_TEXT_CHARS), in.readNullableId());
    }

    @Override
    public void write(ByteWriter out) {
        out.writeString(titleKeyOrText, MAX_TEXT_CHARS);
        out.writeNullableString(subtitleKeyOrText, MAX_TEXT_CHARS);
        out.writeNullableId(icon);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onShowToast(this);
    }
}
