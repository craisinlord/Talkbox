package com.craisinlord.talkbox.core.trade.stock;

import com.craisinlord.talkbox.core.state.store.StateSection;

public final class TradeSections {
    public static final StateSection<TradeStock> STOCK = StateSection.of(
            TradeStockCodec.SECTION, TradeStock::new, TradeStockCodec::decode, TradeStockCodec::encode);

    private TradeSections() {}
}
