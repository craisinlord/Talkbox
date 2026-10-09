package com.craisinlord.talkbox.mc.net;

import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.Protocol;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record TalkboxPayload(byte[] data) implements CustomPacketPayload {
    public static final int MAX_BYTES = NetLimits.MAX_PAYLOAD_BYTES;
    public static final Type<TalkboxPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Protocol.CHANNEL_NAMESPACE, Protocol.CHANNEL_PATH));
    public static final StreamCodec<ByteBuf, TalkboxPayload> STREAM_CODEC =
            ByteBufCodecs.byteArray(MAX_BYTES).map(TalkboxPayload::new, TalkboxPayload::data);

    public TalkboxPayload {
        Objects.requireNonNull(data, "data");
    }

    @Override
    public Type<TalkboxPayload> type() {
        return TYPE;
    }
}
