package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteWriter;

public sealed interface Message permits ClientboundMessage, ServerboundMessage {
    void write(ByteWriter out);
}
