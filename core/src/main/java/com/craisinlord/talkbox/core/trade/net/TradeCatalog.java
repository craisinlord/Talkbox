package com.craisinlord.talkbox.core.trade.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.List;

public record TradeCatalog(boolean first, boolean last, List<CatalogTable> tables) {
    public TradeCatalog {
        tables = List.copyOf(tables);
        TradeNetLimits.range(tables.size(), 0, TradeNetLimits.MAX_CATALOG_TABLES, "tables");
    }

    public static TradeCatalog complete(List<CatalogTable> tables) {
        return new TradeCatalog(true, true, tables);
    }

    public static TradeCatalog read(ByteReader in) throws MalformedMessageException {
        return TradeNetLimits.decode(r -> new TradeCatalog(
                r.readBoolean(),
                r.readBoolean(),
                r.readList(TradeNetLimits.MAX_CATALOG_TABLES, CatalogTable::read)), in);
    }

    public void write(ByteWriter out) {
        out.writeBoolean(first);
        out.writeBoolean(last);
        out.writeList(tables, TradeNetLimits.MAX_CATALOG_TABLES, (o, table) -> table.write(o));
    }
}
