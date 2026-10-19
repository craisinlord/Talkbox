package com.craisinlord.talkbox.core.trade.service;

import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.trade.TradeResult;
import java.util.Objects;

public record ResultView(TradeResult result, TextSource label) {
    public ResultView {
        Objects.requireNonNull(result, "result");
    }
}
