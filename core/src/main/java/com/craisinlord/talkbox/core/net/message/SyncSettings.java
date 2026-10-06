package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record SyncSettings(String json) implements ClientboundMessage {
    public SyncSettings {
        Objects.requireNonNull(json, "json");
    }

    public static SyncSettings read(ByteReader in) throws MalformedMessageException {
        return new SyncSettings(in.readString(NetLimits.MAX_SETTINGS_JSON_CHARS));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeString(json, NetLimits.MAX_SETTINGS_JSON_CHARS);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onSyncSettings(this);
    }
}
