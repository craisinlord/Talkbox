package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.markup.ValueTags;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BinaryOperator;

public record TradeOpen(UUID sessionId, int seq, TbId tradeId, String title, String titleKey, List<OfferPayload> offers,
        List<TextValue> values) {
    public TradeOpen {
        Objects.requireNonNull(sessionId, "sessionId");
        Objects.requireNonNull(tradeId, "tradeId");
        TradeNetLimits.range(seq, 0, Integer.MAX_VALUE, "seq");
        title = title == null ? "" : title;
        offers = OfferPayload.checkUnique(offers);
        values = TextValues.checked(values);
    }

    public TradeOpen(UUID sessionId, int seq, TbId tradeId, String title, String titleKey, List<OfferPayload> offers) {
        this(sessionId, seq, tradeId, title, titleKey, offers, List.of());
    }

    public TradeOpen localized(BinaryOperator<String> translator) {
        return new TradeOpen(sessionId, seq, tradeId, ValueTags.localize(translator, titleKey, title, values), null,
                offers.stream().map(offer -> offer.localized(translator, values)).toList());
    }

    public static TradeOpen read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new TradeOpen(
                r.readUuid(),
                r.readUnsignedVarInt(Integer.MAX_VALUE),
                r.readId(),
                r.readString(TradeNetLimits.MAX_TITLE_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readList(TradeNetLimits.MAX_OFFERS, OfferPayload::read),
                TextValues.read(r)), in);
    }

    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeId(tradeId);
        out.writeString(title, TradeNetLimits.MAX_TITLE_CHARS);
        out.writeNullableString(titleKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeList(offers, TradeNetLimits.MAX_OFFERS, (o, offer) -> offer.write(o));
        TextValues.write(out, values);
    }
}
