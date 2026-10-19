package com.craisinlord.talkbox.core.trade;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import java.util.Objects;

public sealed interface TradeCost {
    long amount();

    TradeCost withAmount(long amount);

    record ItemCost(ItemMatcher matcher, int count) implements TradeCost {
        public ItemCost {
            Objects.requireNonNull(matcher, "matcher");
            if (count < 1) {
                throw new IllegalArgumentException("count must be >= 1");
            }
        }

        @Override
        public long amount() {
            return count;
        }

        @Override
        public TradeCost withAmount(long amount) {
            return new ItemCost(matcher, (int) Math.max(1, Math.min(TradeLimits.MAX_EFFECTIVE_ITEM_COUNT, amount)));
        }

        @Override
        public String toString() {
            return count + "x " + matcher;
        }
    }

    record CurrencyCost(TbId currency, long amount) implements TradeCost {
        public CurrencyCost {
            Objects.requireNonNull(currency, "currency");
            if (amount < 1) {
                throw new IllegalArgumentException("amount must be >= 1");
            }
        }

        @Override
        public TradeCost withAmount(long amount) {
            return new CurrencyCost(currency, Math.max(1, Math.min(TradeLimits.MAX_CURRENCY_AMOUNT, amount)));
        }

        @Override
        public String toString() {
            return amount + " " + currency;
        }
    }
}
