package com.craisinlord.talkbox.core.trade.stock;

import com.craisinlord.talkbox.core.state.store.GlobalState;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import com.craisinlord.talkbox.core.trade.StockLimit;
import java.util.Objects;

public final class TradeStocks {
    private final TradeStock player;
    private final TradeStock global;
    private final Runnable playerChanged;
    private final Runnable globalChanged;

    public TradeStocks(TradeStock player, TradeStock global, Runnable playerChanged, Runnable globalChanged) {
        this.player = Objects.requireNonNull(player, "player");
        this.global = Objects.requireNonNull(global, "global");
        this.playerChanged = playerChanged == null ? () -> {} : playerChanged;
        this.globalChanged = globalChanged == null ? () -> {} : globalChanged;
    }

    public static TradeStocks of(PlayerState player, GlobalState global) {
        TradeStock playerStock = player.sections().get(TradeSections.STOCK);
        TradeStock globalStock = global.sections().get(TradeSections.STOCK);
        return new TradeStocks(playerStock, globalStock,
                () -> player.sections().put(TradeSections.STOCK, playerStock),
                () -> global.sections().put(TradeSections.STOCK, globalStock));
    }

    public static TradeStocks inMemory() {
        return new TradeStocks(new TradeStock(), new TradeStock(), null, null);
    }

    public TradeStock player() {
        return player;
    }

    public TradeStock global() {
        return global;
    }

    public TradeStock forScope(StockLimit.Scope scope) {
        return scope == StockLimit.Scope.GLOBAL ? global : player;
    }

    public void changed(StockLimit.Scope scope) {
        if (scope == StockLimit.Scope.GLOBAL) {
            globalChanged.run();
        } else {
            playerChanged.run();
        }
    }
}
