package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record CostLine(LineKind kind, TbId id, boolean tag, long amount, String components, String label, String labelKey,
        boolean enough) {
    public CostLine {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        TradeNetLimits.range(amount, 1, TradeNetLimits.MAX_AMOUNT, "amount");
        if (kind == LineKind.CURRENCY && (tag || components != null)) {
            throw new IllegalArgumentException("A currency cost has no tag or components");
        }
    }

    public static CostLine item(TbId id, boolean tag, int count, String components, boolean enough) {
        return new CostLine(LineKind.ITEM, id, tag, count, components, null, null, enough);
    }

    public static CostLine currency(TbId id, long amount, String label, String labelKey, boolean enough) {
        return new CostLine(LineKind.CURRENCY, id, false, amount, null, label, labelKey, enough);
    }

    public boolean isCurrency() {
        return kind == LineKind.CURRENCY;
    }

    public static CostLine read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new CostLine(
                r.readEnum(LineKind.class),
                r.readId(),
                r.readBoolean(),
                r.readVarLong(),
                r.readNullableString(TradeNetLimits.MAX_COMPONENTS_CHARS),
                r.readNullableString(TradeNetLimits.MAX_LABEL_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS),
                r.readBoolean()), in);
    }

    public void write(ByteWriter out) {
        out.writeEnum(kind);
        out.writeId(id);
        out.writeBoolean(tag);
        out.writeVarLong(amount);
        out.writeNullableString(components, TradeNetLimits.MAX_COMPONENTS_CHARS);
        out.writeNullableString(label, TradeNetLimits.MAX_LABEL_CHARS);
        out.writeNullableString(labelKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeBoolean(enough);
    }
}
