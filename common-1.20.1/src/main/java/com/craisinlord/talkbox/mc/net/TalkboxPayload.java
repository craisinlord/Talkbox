package com.craisinlord.talkbox.mc.net;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.Protocol;
import java.util.Objects;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

public record TalkboxPayload(byte[] data) {
    public static final int MAX_BYTES = NetLimits.MAX_PAYLOAD_BYTES;
    public static final ResourceLocation CHANNEL = new ResourceLocation(Protocol.CHANNEL_NAMESPACE, Protocol.CHANNEL_PATH);

    public TalkboxPayload {
        Objects.requireNonNull(data, "data");
    }

    public void encode(FriendlyByteBuf buffer) {
        buffer.writeByteArray(data);
    }

    public static TalkboxPayload decode(FriendlyByteBuf buffer) {
        return new TalkboxPayload(buffer.readByteArray(MAX_BYTES));
    }
}
