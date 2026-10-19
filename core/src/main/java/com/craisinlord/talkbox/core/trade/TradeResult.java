package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.Objects;

public sealed interface TradeResult {
    record ItemResult(ItemStackSpec stack) implements TradeResult {
        public ItemResult {
            Objects.requireNonNull(stack, "stack");
        }
    }

    record CurrencyResult(TbId currency, long amount) implements TradeResult {
        public CurrencyResult {
            Objects.requireNonNull(currency, "currency");
            if (amount < 1) {
                throw new IllegalArgumentException("amount must be >= 1");
            }
        }
    }
}
