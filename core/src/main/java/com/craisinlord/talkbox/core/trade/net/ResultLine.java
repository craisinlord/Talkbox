package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record ResultLine(LineKind kind, TbId id, long amount, String components, String label, String labelKey) {
    public ResultLine {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(id, "id");
        TradeNetLimits.range(amount, 1, TradeNetLimits.MAX_AMOUNT, "amount");
        if (kind == LineKind.CURRENCY && components != null) {
            throw new IllegalArgumentException("A currency result has no components");
        }
    }

    public static ResultLine item(TbId id, int count, String components) {
        return new ResultLine(LineKind.ITEM, id, count, components, null, null);
    }

    public static ResultLine currency(TbId id, long amount, String label, String labelKey) {
        return new ResultLine(LineKind.CURRENCY, id, amount, null, label, labelKey);
    }

    public boolean isCurrency() {
        return kind == LineKind.CURRENCY;
    }

    public static ResultLine read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new ResultLine(
                r.readEnum(LineKind.class),
                r.readId(),
                r.readVarLong(),
                r.readNullableString(TradeNetLimits.MAX_COMPONENTS_CHARS),
                r.readNullableString(TradeNetLimits.MAX_LABEL_CHARS),
                r.readNullableString(TradeNetLimits.MAX_TRANSLATE_KEY_CHARS)), in);
    }

    public void write(ByteWriter out) {
        out.writeEnum(kind);
        out.writeId(id);
        out.writeVarLong(amount);
        out.writeNullableString(components, TradeNetLimits.MAX_COMPONENTS_CHARS);
        out.writeNullableString(label, TradeNetLimits.MAX_LABEL_CHARS);
        out.writeNullableString(labelKey, TradeNetLimits.MAX_TRANSLATE_KEY_CHARS);
    }
}
